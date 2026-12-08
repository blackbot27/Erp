package com.example

import android.content.Context
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.*
import com.example.data.preferences.UserPreferences
import com.example.data.repository.ErpRepository
import com.example.data.repository.PlaceholderAiRepository
import com.example.ui.MerchaiApp
import com.example.ui.MerchaiViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MerchaiErpRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var db: MerchaiDatabase
    private lateinit var repo: ErpRepository
    private lateinit var aiRepo: PlaceholderAiRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, MerchaiDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = ErpRepository(db)
        aiRepo = PlaceholderAiRepository(db)
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `multi tenant isolation keeps factory orders and inventory strictly separated`() = runBlocking {
        val ownerA = repo.registerFactoryAndOwner(
            factoryName = "Alpha Knit Ltd",
            factoryType = FactoryType.KNIT,
            country = "BD",
            address = "Dhaka",
            ownerName = "Alice",
            email = "alice@alpha.com",
            password = "password123"
        ).getOrThrow()

        val ownerB = repo.registerFactoryAndOwner(
            factoryName = "Beta Woven Ltd",
            factoryType = FactoryType.WOVEN,
            country = "BD",
            address = "Chittagong",
            ownerName = "Bob",
            email = "bob@beta.com",
            password = "password123"
        ).getOrThrow()

        repo.createOrderWithTna(
            OrderEntity(
                factoryId = ownerA.factoryId,
                poNumber = "PO-A1",
                styleName = "Alpha Polo",
                buyerName = "Buyer A",
                garmentType = FactoryType.KNIT.name,
                quantity = 5000,
                unitPriceUsd = 5.5,
                exFactoryDateEpochMs = System.currentTimeMillis() + 864000000L,
                status = OrderStatus.INQUIRY.name
            ),
            ownerA.email,
            ownerA.role
        )

        val ordersA = repo.observeOrders(ownerA.factoryId).first()
        val ordersB = repo.observeOrders(ownerB.factoryId).first()
        assertEquals(1, ordersA.size)
        assertEquals("PO-A1", ordersA.first().poNumber)
        assertTrue(ordersB.isEmpty())

        repo.saveFabricConsumption(
            FabricConsumptionEntity(
                factoryId = ownerA.factoryId,
                poNumber = "PO-A1",
                styleName = "Alpha Polo",
                garmentType = FactoryType.KNIT.name,
                fabricType = "180 GSM Single Jersey",
                bodyLengthCm = 72.0,
                chestWidthCm = 54.0,
                sleeveLengthCm = 23.0,
                sleeveWidthCm = 20.0,
                allowanceCm = 4.0,
                gsm = 180.0,
                fabricWidthCm = 0.0,
                wastagePct = 8.0,
                orderQty = 5000,
                fabricPricePerUnitUsd = 6.5,
                netPerPiece = 0.182,
                grossPerPiece = 0.1966,
                consumptionPerDozen = 2.36,
                unitLabel = "kg",
                totalFabricRequired = 983.0,
                totalFabricCostUsd = 6389.5
            ),
            ownerA.email,
            ownerA.role
        )
        assertEquals(1, repo.observeFabricConsumptions(ownerA.factoryId).first().size)
        assertTrue(repo.observeFabricConsumptions(ownerB.factoryId).first().isEmpty())
    }

    @Test
    fun `unlimited staff creation and stock issue prevents overdraft`() = runBlocking {
        val owner = repo.registerFactoryAndOwner(
            factoryName = "Knitwear Garments",
            factoryType = FactoryType.SWEATER,
            country = "BD",
            address = "Gazipur",
            ownerName = "Owner",
            email = "owner@knitwear.com",
            password = "password123"
        ).getOrThrow()

        repeat(6) { i ->
            val res = repo.addFactoryUser(owner.factoryId, "Staff $i", "staff$i@knitwear.com", "pass1234", UserRole.MERCHANDISER, owner.email, owner.role)
            assertTrue(res.isSuccess)
        }

        repo.saveInventoryItem(
            InventoryItemEntity(
                factoryId = owner.factoryId,
                sku = "YRN-01",
                name = "Acrylic Yarn",
                category = InventoryCategory.YARN.name,
                unitOfMeasure = "kg",
                currentStock = 100.0,
                reorderLevel = 30.0,
                unitCostUsd = 4.0,
                warehouseLocation = "Yarn Store",
                supplierName = "Mill"
            ),
            owner.email,
            owner.role
        )
        val item = repo.observeInventory(owner.factoryId).first().first()
        val overdraft = repo.recordStockMovement(owner.factoryId, item.id, StockMovementType.ISSUE, 150.0, "Floor", "Test", owner.email, owner.role)
        assertTrue(overdraft.isFailure)

        val validIssue = repo.recordStockMovement(owner.factoryId, item.id, StockMovementType.ISSUE, 80.0, "Floor", "Knitting", owner.email, owner.role)
        assertTrue(validIssue.isSuccess)
        val updatedItem = repo.observeInventory(owner.factoryId).first().first()
        assertEquals(20.0, updatedItem.currentStock, 0.01)
    }

    @Test
    fun `placeholder ai queries real tenant orders and fabric consumption and writes audit log`() = runBlocking {
        val owner = repo.registerFactoryAndOwner(
            factoryName = "AI Test Factory",
            factoryType = FactoryType.COMBINED,
            country = "BD",
            address = "Savar",
            ownerName = "Tariq",
            email = "tariq@aitest.com",
            password = "password123"
        ).getOrThrow()

        repo.createOrderWithTna(
            OrderEntity(
                factoryId = owner.factoryId,
                poNumber = "PO-999",
                styleName = "Delayed Jacket",
                buyerName = "EuroWear",
                garmentType = FactoryType.WOVEN.name,
                quantity = 2000,
                unitPriceUsd = 14.0,
                exFactoryDateEpochMs = System.currentTimeMillis() + 2 * 86400000L,
                status = OrderStatus.DELAYED.name
            ),
            owner.email,
            owner.role
        )

        repo.saveFabricConsumption(
            FabricConsumptionEntity(
                factoryId = owner.factoryId,
                poNumber = "PO-999",
                styleName = "Delayed Jacket",
                garmentType = FactoryType.WOVEN.name,
                fabricType = "Cotton Twill",
                bodyLengthCm = 76.0,
                chestWidthCm = 56.0,
                sleeveLengthCm = 62.0,
                sleeveWidthCm = 22.0,
                allowanceCm = 3.0,
                gsm = 0.0,
                fabricWidthCm = 148.0,
                wastagePct = 5.0,
                orderQty = 2000,
                fabricPricePerUnitUsd = 3.2,
                netPerPiece = 1.15,
                grossPerPiece = 1.21,
                consumptionPerDozen = 14.52,
                unitLabel = "yd",
                totalFabricRequired = 2420.0,
                totalFabricCostUsd = 7744.0
            ),
            owner.email,
            owner.role
        )

        val reply = aiRepo.queryErpAssistant(owner.factoryId, owner.email, owner.role, "Show all delayed orders")
        assertTrue(reply.body.contains("PO-999"))
        val consumptionReply = aiRepo.queryErpAssistant(owner.factoryId, owner.email, owner.role, "Show fabric consumption")
        assertTrue(consumptionReply.body.contains("PO-999"))
        assertTrue(consumptionReply.body.contains("2420.0 yd"))
        val logs = repo.observeAuditLogs(owner.factoryId).first()
        assertTrue(logs.any { it.isAiAction && it.action == "AI_QUERY_PLACEHOLDER" })
    }

    @Test
    fun `auth screen toggles cleanly between sign in and register tabs`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val vm = MerchaiViewModel(repo, aiRepo, UserPreferences(context))
        composeRule.setContent {
            MerchaiApp(viewModel = vm)
        }
        composeRule.waitUntil(timeoutMillis = 5000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            vm.sessionState.value !is com.example.ui.SessionState.Loading
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("auth_tab_signin").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("signin_submit_button").assertExists()

        composeRule.onNodeWithTag("auth_tab_register").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("register_submit_button").assertExists()

        composeRule.onNodeWithTag("auth_tab_signin").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("demo_signin_button").assertExists()
    }

    @Test
    fun `password reset updates owner and staff passwords and optional demo workspace signs in cleanly`() = runBlocking {
        val owner = repo.registerFactoryAndOwner(
            factoryName = "Reset Test Ltd",
            factoryType = FactoryType.KNIT,
            country = "BD",
            address = "Gazipur",
            ownerName = "Nadia",
            email = "nadia@resettest.com",
            password = "OldPass123"
        ).getOrThrow()

        // Clean workspace by default: 0 orders
        assertTrue(repo.observeOrders(owner.factoryId).first().isEmpty())

        // Reset owner password
        assertTrue(repo.resetPasswordByEmail("nadia@resettest.com", "NewPass456").isSuccess)
        assertTrue(repo.authenticate("nadia@resettest.com", "OldPass123").isFailure)
        assertTrue(repo.authenticate("nadia@resettest.com", "NewPass456").isSuccess)

        // Create staff login and verify staff authentication + admin staff password reset
        assertTrue(
            repo.addFactoryUser(
                owner.factoryId,
                "Kamal Merchandiser",
                "kamal@resettest.com",
                "Staff111",
                UserRole.MERCHANDISER,
                owner.email,
                owner.role
            ).isSuccess
        )
        val staffUser = repo.authenticate("kamal@resettest.com", "Staff111").getOrThrow()
        assertEquals(owner.factoryId, staffUser.factoryId)

        assertTrue(repo.resetStaffPassword(owner.factoryId, staffUser.id, "Staff222", owner.email, owner.role).isSuccess)
        assertTrue(repo.authenticate("kamal@resettest.com", "Staff111").isFailure)
        assertTrue(repo.authenticate("kamal@resettest.com", "Staff222").isSuccess)

        // Optional demo workspace creates and signs into populated workspace
        val demoUser = repo.signInOrCreateDemoWorkspace().getOrThrow()
        assertEquals("demo@merchai.erp", demoUser.email)
        assertTrue(repo.observeOrders(demoUser.factoryId).first().isNotEmpty())
    }

    @Test
    fun `demo sign in opens dashboard and bottom tabs navigate cleanly across modules`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val vm = MerchaiViewModel(repo, aiRepo, UserPreferences(context))
        composeRule.setContent {
            MerchaiApp(viewModel = vm)
        }
        composeRule.waitForIdle()

        composeRule.waitUntil(timeoutMillis = 5000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            vm.sessionState.value !is com.example.ui.SessionState.Loading
        }
        composeRule.waitForIdle()

        // Clicking sign in with empty fields shows inline error banner
        composeRule.onNodeWithTag("signin_submit_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("auth_error_banner").assertExists()

        // Optional demo sign in opens main ERP dashboard with bottom nav tabs
        composeRule.onNodeWithTag("demo_signin_button").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            val state = vm.sessionState.value
            val err = vm.authError.value
            if (err != null) throw AssertionError("Auth error occurred: $err")
            state is com.example.ui.SessionState.SignedIn
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("nav_merch").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tab_fabric_consumption").assertExists()

        composeRule.onNodeWithTag("nav_floor").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tab_ie").assertExists()

        composeRule.onNodeWithTag("nav_admin").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tab_hr_payroll").assertExists()

        composeRule.onNodeWithTag("nav_ai").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ai_prompt_input").assertExists()
    }

    @Test
    fun `register factory form validates and opens dashboard on valid submit`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val vm = MerchaiViewModel(repo, aiRepo, UserPreferences(context))
        composeRule.setContent {
            MerchaiApp(viewModel = vm)
        }
        composeRule.waitUntil(timeoutMillis = 5000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            vm.sessionState.value !is com.example.ui.SessionState.Loading
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("auth_tab_register").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("register_factory_name_input").performScrollTo().performTextInput("Delta Apparel Ltd")
        composeRule.onNodeWithTag("register_owner_name_input").performScrollTo().performTextInput("Sadia Owner")
        composeRule.onNodeWithTag("register_email_input").performScrollTo().performTextInput("sadia@deltaapparel.com")
        composeRule.onNodeWithTag("register_password_input").performScrollTo().performTextInput("Secret99")

        composeRule.onNodeWithTag("register_submit_button").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            val err = vm.authError.value
            if (err != null) throw AssertionError("Register error occurred: $err")
            vm.sessionState.value is com.example.ui.SessionState.SignedIn
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_dashboard").assertExists()
    }
}

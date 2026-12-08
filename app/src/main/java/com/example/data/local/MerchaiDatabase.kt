package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        FactoryEntity::class,
        UserEntity::class,
        ProductionUnitEntity::class,
        DepartmentEntity::class,
        BuyerEntity::class,
        SupplierEntity::class,
        OrderEntity::class,
        TnaMilestoneEntity::class,
        CostingEntity::class,
        FabricConsumptionEntity::class,
        ProductionLogEntity::class,
        InventoryItemEntity::class,
        StockMovementEntity::class,
        IeBulletinEntity::class,
        QualityInspectionEntity::class,
        CommercialDocEntity::class,
        EmployeeEntity::class,
        FinanceTransactionEntity::class,
        AuditLogEntity::class,
        NotificationEntity::class,
        PlatformSettingsEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class MerchaiDatabase : RoomDatabase() {
    abstract fun authFactoryDao(): AuthFactoryDao
    abstract fun merchandisingDao(): MerchandisingDao
    abstract fun operationsDao(): OperationsDao
    abstract fun adminFinanceDao(): AdminFinanceDao

    companion object {
        @Volatile
        private var INSTANCE: MerchaiDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `fabric_consumptions` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `factoryId` INTEGER NOT NULL,
                        `poNumber` TEXT NOT NULL,
                        `styleName` TEXT NOT NULL,
                        `garmentType` TEXT NOT NULL,
                        `fabricType` TEXT NOT NULL,
                        `bodyLengthCm` REAL NOT NULL,
                        `chestWidthCm` REAL NOT NULL,
                        `sleeveLengthCm` REAL NOT NULL,
                        `sleeveWidthCm` REAL NOT NULL,
                        `allowanceCm` REAL NOT NULL,
                        `gsm` REAL NOT NULL,
                        `fabricWidthCm` REAL NOT NULL,
                        `wastagePct` REAL NOT NULL,
                        `orderQty` INTEGER NOT NULL,
                        `fabricPricePerUnitUsd` REAL NOT NULL,
                        `netPerPiece` REAL NOT NULL,
                        `grossPerPiece` REAL NOT NULL,
                        `consumptionPerDozen` REAL NOT NULL,
                        `unitLabel` TEXT NOT NULL,
                        `totalFabricRequired` REAL NOT NULL,
                        `totalFabricCostUsd` REAL NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_fabric_consumptions_factoryId` ON `fabric_consumptions` (`factoryId`)"
                )
            }
        }

        fun getInstance(context: Context): MerchaiDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MerchaiDatabase::class.java,
                    "merchai_erp.db"
                ).addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigrationOnDowngrade(dropAllTables = true)
                    .build().also { INSTANCE = it }
            }
        }
    }
}

package ar.com.listadomestica.data

import android.content.Context
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "shopping_lists")
data class ShoppingListEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
    /** Identificador en el servidor si se comparte en vivo; null si vive solo en este teléfono. */
    val remoteId: String? = null,
    /** Clave con la que se cifra la lista en vivo. Nunca se sube. */
    val liveKey: String? = null
)

/** Un artículo existe una sola vez por lista. [needed]: true = falta comprar, false = ya tenemos. */
@Entity(
    tableName = "shopping_items",
    foreignKeys = [ForeignKey(
        entity = ShoppingListEntity::class,
        parentColumns = ["id"],
        childColumns = ["listId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("listId")]
)
data class ShoppingItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val listId: Long,
    val name: String,
    val note: String = "",
    val needed: Boolean = true,
    /** Lugar en el recorrido del súper; null mientras no se haya aprendido. */
    val position: Int? = null,
    /** Identificador en el servidor, solo en listas compartidas en vivo. */
    val remoteId: String? = null
)

@Dao
interface ShoppingDao {
    @Query("SELECT * FROM shopping_lists ORDER BY createdAt, id")
    fun observeLists(): Flow<List<ShoppingListEntity>>

    @Query("SELECT * FROM shopping_items WHERE listId = :listId ORDER BY name COLLATE LOCALIZED")
    fun observeItems(listId: Long): Flow<List<ShoppingItemEntity>>

    @Query("SELECT * FROM shopping_items WHERE listId = :listId")
    suspend fun itemsOf(listId: Long): List<ShoppingItemEntity>

    @Query("SELECT * FROM shopping_lists ORDER BY createdAt, id")
    suspend fun allLists(): List<ShoppingListEntity>

    @Query("SELECT * FROM shopping_lists WHERE id = :id")
    suspend fun list(id: Long): ShoppingListEntity?

    @Query("SELECT * FROM shopping_lists WHERE remoteId = :remoteId")
    suspend fun listByRemoteId(remoteId: String): ShoppingListEntity?

    @Query("DELETE FROM shopping_lists WHERE remoteId IS NULL")
    suspend fun deleteLocalLists()

    @Query("UPDATE shopping_lists SET remoteId = :remoteId, liveKey = :liveKey WHERE id = :id")
    suspend fun setLive(id: Long, remoteId: String?, liveKey: String?)

    @Query("UPDATE shopping_items SET remoteId = :remoteId WHERE id = :id")
    suspend fun setItemRemoteId(id: Long, remoteId: String?)

    @Query("SELECT * FROM shopping_items WHERE id = :id")
    suspend fun item(id: Long): ShoppingItemEntity?

    @Query("SELECT COUNT(*) FROM shopping_lists")
    suspend fun listCount(): Int

    @Insert
    suspend fun insertList(list: ShoppingListEntity): Long

    @Query("UPDATE shopping_lists SET name = :name WHERE id = :id")
    suspend fun renameList(id: Long, name: String)

    @Query("DELETE FROM shopping_lists WHERE id = :id")
    suspend fun deleteList(id: Long)

    @Insert
    suspend fun insertItem(item: ShoppingItemEntity): Long

    @Update
    suspend fun updateItem(item: ShoppingItemEntity)

    @Query("UPDATE shopping_items SET needed = :needed WHERE id = :id")
    suspend fun setNeeded(id: Long, needed: Boolean)

    @Query("UPDATE shopping_items SET position = :position WHERE id = :id")
    suspend fun setPosition(id: Long, position: Int?)

    @Query("UPDATE shopping_items SET position = NULL WHERE listId = :listId")
    suspend fun forgetOrder(listId: Long)

    @Query("DELETE FROM shopping_items WHERE id = :id")
    suspend fun deleteItem(id: Long)
}

@Database(
    entities = [ShoppingListEntity::class, ShoppingItemEntity::class],
    version = 4,
    exportSchema = false
)
abstract class ShoppingDatabase : RoomDatabase() {
    abstract fun shoppingDao(): ShoppingDao

    companion object {
        /** 0.4: orden del recorrido. Solo agrega una columna vacía; no toca los datos. */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE shopping_items ADD COLUMN position INTEGER")
            }
        }

        /** 0.5: listas en vivo. También son columnas nuevas y vacías. */
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE shopping_lists ADD COLUMN remoteId TEXT")
                db.execSQL("ALTER TABLE shopping_items ADD COLUMN remoteId TEXT")
            }
        }

        /** 0.6: cifrado. Las listas en vivo de la 0.5 no tenían clave: quedan como listas propias. */
        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE shopping_lists ADD COLUMN liveKey TEXT")
                db.execSQL("UPDATE shopping_lists SET remoteId = NULL")
                db.execSQL("UPDATE shopping_items SET remoteId = NULL")
            }
        }

        @Volatile private var instance: ShoppingDatabase? = null
        fun get(context: Context): ShoppingDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ShoppingDatabase::class.java,
                    "lista-domestica.db"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4).build().also { instance = it }
            }
    }
}

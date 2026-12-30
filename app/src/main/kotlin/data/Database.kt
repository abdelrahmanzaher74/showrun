package io.github.abdelrahmanzaher74.showrun.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Relation
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** [password], [enablePassword] and the config in [BackupRow] are encrypted by [Vault]. */
@Entity(tableName = "routers")
class RouterRow(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val host: String,
    val port: Int,
    val username: String,
    val password: ByteArray,
    val enablePassword: ByteArray?,
    val oldEncryption: Boolean,
    val trustedKey: ByteArray?,
    val trustedAt: Long?,
    val demo: Boolean = false,
)

/** What the last read found. Kept apart from the login, so a read never rewrites it. */
@Entity(
    tableName = "readings",
    foreignKeys = [ForeignKey(RouterRow::class, ["id"], ["routerId"], onDelete = ForeignKey.CASCADE)],
)
data class ReadingRow(
    @PrimaryKey val routerId: Long,
    val model: String? = null,
    val ios: String? = null,
    val uptime: String? = null,
    val readAt: Long? = null,
    val problem: Problem? = null,
    val problemDetail: String? = null,
    val offeredKey: ByteArray? = null,
)

@Entity(
    tableName = "interfaces",
    primaryKeys = ["routerId", "name"],
    foreignKeys = [ForeignKey(RouterRow::class, ["id"], ["routerId"], onDelete = ForeignKey.CASCADE)],
)
data class InterfaceRow(
    val routerId: Long,
    val name: String,
    val position: Int,
    val address: String?,
    val state: String,
    val description: String?,
)

@Entity(
    tableName = "backups",
    indices = [Index("routerId")],
    foreignKeys = [ForeignKey(RouterRow::class, ["id"], ["routerId"], onDelete = ForeignKey.CASCADE)],
)
class BackupRow(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val routerId: Long,
    val takenAt: Long,
    val config: ByteArray,
    val high: Int,
    val medium: Int,
    val low: Int,
    val added: Int,
    val removed: Int,
)

/** A backup without its config, for lists. */
data class BackupSummary(
    val id: Long,
    val routerId: Long,
    val takenAt: Long,
    val high: Int,
    val medium: Int,
    val low: Int,
    val added: Int,
    val removed: Int,
)

class RouterWithState(
    @Embedded val router: RouterRow,
    @Relation(parentColumn = "id", entityColumn = "routerId") val reading: ReadingRow?,
    @Relation(parentColumn = "id", entityColumn = "routerId") val interfaces: List<InterfaceRow>,
    @Relation(parentColumn = "id", entityColumn = "routerId", entity = BackupRow::class) val backups: List<BackupSummary>,
)

@Dao
interface RouterDao {
    @Transaction
    @Query("SELECT * FROM routers ORDER BY id")
    fun routers(): Flow<List<RouterWithState>>

    @Transaction
    @Query("SELECT * FROM routers WHERE id = :id")
    fun router(id: Long): Flow<RouterWithState?>

    @Query("SELECT * FROM routers WHERE id = :id")
    suspend fun login(id: Long): RouterRow?

    @Query("SELECT id FROM routers WHERE demo = 1")
    suspend fun demoId(): Long?

    @Insert
    suspend fun insert(router: RouterRow): Long

    @Update
    suspend fun update(router: RouterRow)

    @Query("UPDATE routers SET trustedKey = :key, trustedAt = :at WHERE id = :id")
    suspend fun trust(id: Long, key: ByteArray, at: Long)

    @Query("DELETE FROM routers WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM readings WHERE routerId = :id")
    suspend fun reading(id: Long): ReadingRow?

    @Insert(onConflict = androidx.room.OnConflictStrategy.REPLACE)
    suspend fun save(reading: ReadingRow)

    @Query("DELETE FROM interfaces WHERE routerId = :id")
    suspend fun clearInterfaces(id: Long)

    @Insert
    suspend fun insert(interfaces: List<InterfaceRow>)

    @Insert
    suspend fun insert(backup: BackupRow): Long

    @Query("SELECT * FROM backups WHERE routerId = :id ORDER BY id DESC LIMIT 1")
    suspend fun latestBackup(id: Long): BackupRow?

    @Query("SELECT * FROM backups WHERE id = :id")
    suspend fun backup(id: Long): BackupRow?

    @Query("SELECT * FROM backups WHERE routerId = :routerId AND id < :id ORDER BY id DESC LIMIT 1")
    suspend fun backupBefore(routerId: Long, id: Long): BackupRow?

    /** Saves one successful read in a single step, so the screens never show half of it. */
    @Transaction
    suspend fun save(reading: ReadingRow, interfaces: List<InterfaceRow>, backup: BackupRow?) {
        save(reading)
        clearInterfaces(reading.routerId)
        insert(interfaces)
        backup?.let { insert(it) }
    }
}

@Database(entities = [RouterRow::class, ReadingRow::class, InterfaceRow::class, BackupRow::class], version = 1, exportSchema = false)
abstract class ShowRunDatabase : RoomDatabase() {
    abstract fun routers(): RouterDao
}

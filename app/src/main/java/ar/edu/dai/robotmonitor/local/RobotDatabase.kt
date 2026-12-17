package ar.edu.dai.robotmonitor.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "robots")
data class RobotEntity(
    @PrimaryKey val id: String,
    val name: String,
    val sector: String,
    val battery: Int,
    val status: String,
    val updatedAt: Long
)

/**
 * Fila única con el momento de la última consulta exitosa. Sin ella, una tabla `robots` vacía
 * no permite saber, después de reabrir la app, si la flota está vacía o si nunca se consultó.
 */
@Entity(tableName = "sincronizacion")
data class SincronizacionEntity(
    @PrimaryKey val id: Int = 1,
    val sincronizadaEn: Long
)

/** [robot] es null cuando hubo sincronización y la flota está vacía. */
data class FilaFlota(
    val sincronizadaEn: Long,
    @Embedded val robot: RobotEntity?
)

@Dao
interface RobotDao {
    /**
     * Sin filas: nunca hubo una consulta exitosa. Una sola consulta lee ambas tablas, así cada
     * emisión es una foto coherente y no una mezcla de la flota nueva con la sincronización vieja.
     */
    @Query(
        """
        SELECT s.sincronizadaEn AS sincronizadaEn, r.*
        FROM sincronizacion s LEFT JOIN robots r
        ORDER BY r.id
        """
    )
    fun observarFlota(): Flow<List<FilaFlota>>

    @Query("DELETE FROM robots")
    suspend fun eliminarTodos()

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertarTodos(robots: List<RobotEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun registrarSincronizacion(sincronizacion: SincronizacionEntity)

    /** Todo o nada: si falla una inserción se revierte también el borrado. */
    @Transaction
    suspend fun reemplazarFlota(robots: List<RobotEntity>, sincronizadaEn: Long) {
        eliminarTodos()
        insertarTodos(robots)
        registrarSincronizacion(SincronizacionEntity(sincronizadaEn = sincronizadaEn))
    }
}

/** Agrega `sincronizacion` y conserva los robots que ya estuvieran guardados con la versión 1. */
private val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS sincronizacion " +
                "(id INTEGER NOT NULL, sincronizadaEn INTEGER NOT NULL, PRIMARY KEY(id))"
        )
        db.execSQL(
            "INSERT INTO sincronizacion (id, sincronizadaEn) " +
                "SELECT 1, fecha FROM (SELECT MAX(updatedAt) AS fecha FROM robots) WHERE fecha IS NOT NULL"
        )
    }
}

@Database(
    entities = [RobotEntity::class, SincronizacionEntity::class],
    version = 2,
    exportSchema = false
)
abstract class RobotDatabase : RoomDatabase() {
    abstract fun robotDao(): RobotDao

    companion object {
        @Volatile private var instance: RobotDatabase? = null
        fun get(context: Context): RobotDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext,
                RobotDatabase::class.java, "robots.db")
                .addMigrations(MIGRATION_1_2)
                .build().also { instance = it }
        }
    }
}

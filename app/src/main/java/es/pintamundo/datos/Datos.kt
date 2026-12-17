package es.pintamundo.datos

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import es.pintamundo.logica.Grupo
import kotlinx.coroutines.flow.Flow

/** Un niño que pinta: nombre, edad, un avatar para reconocerse sin leer y sus ajustes. */
@Entity(tableName = "perfiles")
data class Perfil(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nombre: String,
    val edad: Int,
    val avatar: String,
    /** Grupo elegido por los padres (A, B o C); null = el que toca por la edad. */
    val grupoElegido: String? = null,
    val creado: Long = System.currentTimeMillis(),
    /** Herramientas al otro lado de la pantalla. */
    @ColumnInfo(defaultValue = "0") val zurdo: Boolean = false,
    @ColumnInfo(defaultValue = "1") val sonidos: Boolean = true,
    @ColumnInfo(defaultValue = "1") val confeti: Boolean = true,
    /** Decir en voz alta el nombre del color elegido. */
    @ColumnInfo(defaultValue = "0") val voz: Boolean = false,
    /** Últimos colores usados (ARGB en hexadecimal, separados por comas; el primero, el más reciente). */
    @ColumnInfo(defaultValue = "''") val recientes: String = "",
) {
    val grupo: Grupo get() = Grupo.deLetra(grupoElegido) ?: Grupo.deEdad(edad)

    val coloresRecientes: List<Int>
        get() = recientes.split(',').mapNotNull { it.toLongOrNull(16)?.toInt() }

    fun conReciente(argb: Int): Perfil {
        val lista = (listOf(argb) + coloresRecientes.filter { it != argb }).take(MAX_RECIENTES)
        return copy(recientes = lista.joinToString(",") { "%08X".format(it) })
    }

    companion object {
        const val MAX_RECIENTES = 8
    }
}

/**
 * Un dibujo empezado o terminado por un perfil. Las zonas no se guardan: se recalculan igual con [tamano],
 * [ladoCelda] y [semilla]. [colores]: colores de las zonas como texto; las acciones completas (trazos a mano,
 * orden para la repetición) van en un fichero aparte (ver `Casa`).
 */
@Entity(tableName = "obras")
data class Obra(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val perfilId: Long,
    val dibujoId: String,
    val tamano: String,
    /** Lado de las celdas en píxeles del lienzo de trabajo (0 = sin dividir). */
    val ladoCelda: Int,
    val semilla: Long,
    val colores: String = "",
    val terminada: Boolean = false,
    val creada: Long = System.currentTimeMillis(),
    val actualizada: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "0") val porNumeros: Boolean = false,
)

/** Un dibujo importado (foto o imagen convertida en líneas); sus líneas van en un PNG aparte. */
@Entity(tableName = "importados")
data class Importado(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nombre: String,
    val creado: Long = System.currentTimeMillis(),
) {
    val dibujoId: String get() = "i-$id"
}

@Dao
interface PerfilesDao {
    @Query("SELECT * FROM perfiles ORDER BY creado")
    fun todos(): Flow<List<Perfil>>

    @Insert
    suspend fun insertar(p: Perfil): Long

    @Update
    suspend fun actualizar(p: Perfil)

    @Delete
    suspend fun borrar(p: Perfil)
}

@Dao
interface ObrasDao {
    @Query("SELECT * FROM obras WHERE perfilId = :perfilId ORDER BY actualizada DESC")
    fun dePerfil(perfilId: Long): Flow<List<Obra>>

    @Query("SELECT * FROM obras WHERE id = :id")
    suspend fun obra(id: Long): Obra?

    @Insert
    suspend fun insertar(o: Obra): Long

    @Query("UPDATE obras SET colores = :colores, terminada = :terminada, actualizada = :cuando WHERE id = :id")
    suspend fun guardar(id: Long, colores: String, terminada: Boolean, cuando: Long = System.currentTimeMillis())

    @Query("DELETE FROM obras WHERE id = :id")
    suspend fun borrar(id: Long)

    @Query("SELECT id FROM obras WHERE perfilId = :perfilId")
    suspend fun idsDePerfil(perfilId: Long): List<Long>

    @Query("SELECT id FROM obras WHERE dibujoId = :dibujoId")
    suspend fun idsDeDibujo(dibujoId: String): List<Long>

    @Query("DELETE FROM obras WHERE perfilId = :perfilId")
    suspend fun borrarDePerfil(perfilId: Long)

    @Query("DELETE FROM obras WHERE dibujoId = :dibujoId")
    suspend fun borrarDeDibujo(dibujoId: String)
}

@Dao
interface ImportadosDao {
    @Query("SELECT * FROM importados ORDER BY creado DESC")
    fun todos(): Flow<List<Importado>>

    @Insert
    suspend fun insertar(i: Importado): Long

    @Query("DELETE FROM importados WHERE id = :id")
    suspend fun borrar(id: Long)
}

@Database(entities = [Perfil::class, Obra::class, Importado::class], version = 2, exportSchema = false)
abstract class BaseDatos : RoomDatabase() {
    abstract fun perfiles(): PerfilesDao
    abstract fun obras(): ObrasDao
    abstract fun importados(): ImportadosDao

    companion object {
        /** 0.1 → 1.0: ajustes de perfil, pintar por números y dibujos importados (sin perder nada). */
        val DE_1_A_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE perfiles ADD COLUMN zurdo INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE perfiles ADD COLUMN sonidos INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE perfiles ADD COLUMN confeti INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE perfiles ADD COLUMN voz INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE perfiles ADD COLUMN recientes TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE obras ADD COLUMN porNumeros INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS importados (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "nombre TEXT NOT NULL, creado INTEGER NOT NULL)",
                )
            }
        }

        fun abrir(ctx: Context): BaseDatos =
            Room.databaseBuilder(ctx, BaseDatos::class.java, "pintamundo.db").addMigrations(DE_1_A_2).build()
    }
}

package info.upump.database

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.sql.DriverManager

class Migration3To4Test {

    private val connection = DriverManager.getConnection("jdbc:sqlite::memory:")

    @Before
    fun createV3Schema() {
        connection.createStatement().execute(
            """
            CREATE TABLE exercises (
                _id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                comment TEXT,
                description_id INTEGER,
                type_exercise TEXT,
                default_type INTEGER NOT NULL,
                template INTEGER NOT NULL,
                start_date TEXT NOT NULL,
                finish_date TEXT NOT NULL,
                parent_id INTEGER
            )
            """.trimIndent()
        )
        // тренировка 10: упражнения в порядке вставки 1, 2, 3
        listOf(10L, 10L, 10L, 20L, 20L).forEach { parentId ->
            connection.createStatement().execute(
                """
                INSERT INTO exercises (comment, description_id, type_exercise, default_type, template, start_date, finish_date, parent_id)
                VALUES ('ex', 1, 'CALVES', 0, 0, '01.01.2024', '02.01.2024', $parentId)
                """.trimIndent()
            )
        }
    }

    @After
    fun closeConnection() {
        connection.close()
    }

    private fun runMigration() {
        connection.createStatement().execute(RoomDB.MIGRATION_3_TO_4_SQL_ADD_COLUMN)
        RoomDB.MIGRATION_3_TO_4_SQL_FILL_ORDER
            .split(";")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .forEach { connection.createStatement().execute(it) }
    }

    private fun orderIndexOf(id: Long): Int =
        connection.createStatement()
            .executeQuery("SELECT order_index FROM exercises WHERE _id = $id")
            .let { it.next(); it.getInt(1) }

    @Test
    fun migration_3_to_4_fills_order_index_by_current_row_order() {
        runMigration()

        // тренировка 10: порядок = порядку _id внутри parent_id
        assertEquals(0, orderIndexOf(1))
        assertEquals(1, orderIndexOf(2))
        assertEquals(2, orderIndexOf(3))
        // тренировка 20: нумерация начинается заново
        assertEquals(0, orderIndexOf(4))
        assertEquals(1, orderIndexOf(5))
    }

    @Test
    fun migration_3_to_4_fill_is_idempotent() {
        runMigration()
        RoomDB.MIGRATION_3_TO_4_SQL_FILL_ORDER
            .split(";")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .forEach { connection.createStatement().execute(it) }

        assertEquals(0, orderIndexOf(1))
        assertEquals(1, orderIndexOf(2))
        assertEquals(2, orderIndexOf(3))
        assertEquals(0, orderIndexOf(4))
        assertEquals(1, orderIndexOf(5))
    }
}

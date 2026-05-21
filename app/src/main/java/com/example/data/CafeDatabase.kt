package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

// Entities
@Entity(tableName = "menu_items")
data class MenuItem(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val description: String,
    val price: Double,
    val category: String,
    val imageRes: Int? = null,
    val stockQuantity: Int = 0
)

@Entity(tableName = "orders")
data class Order(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val status: String = "Pending", // Pending, Paid, Completed, Cancelled
    val totalAmount: Double = 0.0
)

@Entity(
    tableName = "order_items",
    foreignKeys = [
        ForeignKey(
            entity = Order::class,
            parentColumns = ["id"],
            childColumns = ["orderId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = MenuItem::class,
            parentColumns = ["id"],
            childColumns = ["menuItemId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index("orderId"), Index("menuItemId")]
)
data class OrderItem(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val orderId: Int,
    val menuItemId: Int,
    val quantity: Int,
    val priceAtTime: Double // Price can change, record it at the time of order
)

data class OrderWithItems(
    @Embedded val order: Order,
    @Relation(
        parentColumn = "id",
        entityColumn = "orderId"
    )
    val items: List<OrderItem>
)

// DAO
@Dao
interface CafeDao {
    @Query("SELECT * FROM menu_items ORDER BY category, name")
    fun getAllMenuItems(): Flow<List<MenuItem>>

    @Query("SELECT * FROM menu_items WHERE id = :id")
    suspend fun getMenuItemById(id: Int): MenuItem?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMenuItem(menuItem: MenuItem)

    @Update
    suspend fun updateMenuItem(menuItem: MenuItem)

    @Delete
    suspend fun deleteMenuItem(menuItem: MenuItem)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrder(order: Order): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrderItems(orderItems: List<OrderItem>)

    @Query("SELECT * FROM orders ORDER BY timestamp DESC")
    fun getAllOrders(): Flow<List<Order>>
    
    @Transaction
    @Query("SELECT * FROM orders ORDER BY timestamp DESC")
    fun getAllOrdersWithItems(): Flow<List<OrderWithItems>>

    @Update
    suspend fun updateOrder(order: Order)

    @Query("SELECT * FROM menu_items WHERE stockQuantity <= :threshold")
    fun getLowStockItems(threshold: Int = 5): Flow<List<MenuItem>>
}

// Database
@Database(entities = [MenuItem::class, Order::class, OrderItem::class], version = 1, exportSchema = false)
abstract class CafeDatabase : RoomDatabase() {
    abstract fun cafeDao(): CafeDao
}

// Repository
class CafeRepository(private val dao: CafeDao) {
    val allMenuItems = dao.getAllMenuItems()
    val lowStockItems = dao.getLowStockItems()
    val allOrdersWithItems = dao.getAllOrdersWithItems()

    suspend fun addOrUpdateMenuItem(item: MenuItem) {
        if (item.id == 0) dao.insertMenuItem(item)
        else dao.updateMenuItem(item)
    }

    suspend fun createOrder(order: Order, items: List<OrderItem>) {
        val orderId = dao.insertOrder(order).toInt()
        val itemsWithOrderId = items.map { it.copy(orderId = orderId) }
        dao.insertOrderItems(itemsWithOrderId)
        
        // Deduct stock
        itemsWithOrderId.forEach { orderItem ->
            val menuItem = dao.getMenuItemById(orderItem.menuItemId)
            if (menuItem != null) {
                dao.updateMenuItem(menuItem.copy(stockQuantity = maxOf(0, menuItem.stockQuantity - orderItem.quantity)))
            }
        }
    }

    suspend fun updateOrderStatus(order: Order, newStatus: String) {
        dao.updateOrder(order.copy(status = newStatus))
        // Background sync could conceptually be triggered here.
    }
}

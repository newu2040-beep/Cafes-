package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items as lazyItems
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.MenuItem
import com.example.viewmodel.CafeViewModel
import com.example.viewmodel.PaymentStatus

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PosScreen(viewModel: CafeViewModel, onCheckoutSuccess: () -> Unit) {
    val context = LocalContext.current
    val menuItems by viewModel.menuItems.collectAsState()
    val cart by viewModel.cart.collectAsState()
    val paymentStatus by viewModel.paymentStatus.collectAsState()

    var showCartSheet by remember { mutableStateOf(false) }

    Scaffold(
        floatingActionButton = {
            if (cart.isNotEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = { showCartSheet = true },
                    icon = { Icon(Icons.Default.CheckCircle, contentDescription = "Cart") },
                    text = { 
                        val total = cart.entries.sumOf { it.key.price * it.value }
                        Text("Cart (${cart.values.sum()}) - $${String.format("%.2f", total)}")
                    }
                )
            }
        }
    ) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 140.dp),
            modifier = Modifier.fillMaxSize().padding(padding).padding(8.dp),
            contentPadding = PaddingValues(bottom = 80.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(menuItems) { item ->
                OutlinedCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.addToCart(item) },
                    colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (item.imageRes != null) {
                            Image(
                                painter = painterResource(id = item.imageRes),
                                contentDescription = item.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxWidth().height(100.dp).clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                            )
                        } else {
                            Box(modifier = Modifier.fillMaxWidth().height(100.dp).background(MaterialTheme.colorScheme.surfaceVariant))
                        }
                        
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(item.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(2.dp))
                            Text("$${String.format("%.2f", item.price)}", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            Text("Stock: ${item.stockQuantity}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }

    if (showCartSheet) {
        ModalBottomSheet(
            onDismissRequest = { 
                if (paymentStatus !is PaymentStatus.Processing) showCartSheet = false 
            }
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                Text("Current Order", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(16.dp))
                
                if (cart.isEmpty()) {
                    Text("Cart is empty", modifier = Modifier.padding(16.dp))
                } else {
                    LazyColumn(modifier = Modifier.weight(1f, fill = false)) {
                         lazyItems(cart.entries.toList()) { (item, qty) ->
                             Row(
                                 modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                 horizontalArrangement = Arrangement.SpaceBetween,
                                 verticalAlignment = Alignment.CenterVertically
                             ) {
                                 Column(modifier = Modifier.weight(1f)) {
                                     Text(item.name, fontWeight = FontWeight.Bold)
                                     Text("$${String.format("%.2f", item.price)} x $qty = $${String.format("%.2f", item.price * qty)}")
                                 }
                                 Row(verticalAlignment = Alignment.CenterVertically) {
                                     IconButton(onClick = { viewModel.removeFromCart(item) }) {
                                         Icon(Icons.Default.Remove, contentDescription = "Remove")
                                     }
                                     Text("$qty", modifier = Modifier.padding(horizontal = 8.dp))
                                     IconButton(onClick = { viewModel.addToCart(item) }) {
                                         Icon(Icons.Default.Add, contentDescription = "Add")
                                     }
                                 }
                             }
                         }
                    }
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    val total = cart.entries.sumOf { it.key.price * it.value }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Total", style = MaterialTheme.typography.titleLarge)
                        Text("$${String.format("%.2f", total)}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                    Button(
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                        enabled = paymentStatus !is PaymentStatus.Processing,
                        onClick = { viewModel.checkout { 
                            showCartSheet = false
                            onCheckoutSuccess()
                        } }
                    ) {
                        if (paymentStatus is PaymentStatus.Processing) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(24.dp))
                        } else {
                            Text("Process Card Payment Mock")
                        }
                    }
                    if (paymentStatus is PaymentStatus.Error) {
                        Text((paymentStatus as PaymentStatus.Error).message, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp))
                    }
                    Spacer(modifier = Modifier.height(32.dp))
                }
            }
        }
    }
}

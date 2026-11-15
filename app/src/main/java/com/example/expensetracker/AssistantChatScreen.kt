package com.example.expensetracker

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.os.Build
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import java.io.File
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssistantChatScreen(
    viewModel: ExpenseViewModel,
    onSavedSuccess: () -> Unit
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    val formatter = remember { NumberFormat.getNumberInstance(Locale("vi", "VN")) }
    var inputText by remember { mutableStateOf("") }
    var receiptToConfirm by remember { mutableStateOf<ScannedReceiptResult?>(null) }
    var previewImage by remember { mutableStateOf<Bitmap?>(null) }
    val listState = rememberLazyListState()

    LaunchedEffect(viewModel.chatMessages.size, viewModel.chatMessages.lastOrNull()?.text) {
        if (viewModel.chatMessages.isNotEmpty()) {
            listState.animateScrollToItem(viewModel.chatMessages.size - 1)
        }
    }

    val tempImageUri = remember {
        val tempFile = File(context.cacheDir, "captured_receipt.jpg")
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", tempFile)
    }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        if (success) {
            val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, tempImageUri))
            } else {
                @Suppress("DEPRECATION")
                MediaStore.Images.Media.getBitmap(context.contentResolver, tempImageUri)
            }
            viewModel.attachPendingImage(bitmap)
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri))
            } else {
                @Suppress("DEPRECATION")
                MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
            }
            viewModel.attachPendingImage(bitmap)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(viewModel.chatMessages, key = { it.id }) { msg ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start
                ) {
                    Surface(
                        modifier = Modifier.widthIn(max = 275.dp),
                        shape = RoundedCornerShape(
                            topStart = 14.dp,
                            topEnd = 14.dp,
                            bottomStart = if (msg.isUser) 14.dp else 4.dp,
                            bottomEnd = if (msg.isUser) 4.dp else 14.dp
                        ),
                        color = if (msg.isUser) NotionAccent else NotionCard,
                        border = if (msg.isUser) null else BorderStroke(1.dp, NotionBorder)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                            if (msg.imageBitmap != null) {
                                Image(
                                    bitmap = msg.imageBitmap.asImageBitmap(),
                                    contentDescription = "Hóa đơn",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(150.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { previewImage = msg.imageBitmap }
                                )
                                if (msg.text.isNotBlank()) Spacer(Modifier.height(6.dp))
                            }

                            if (msg.text.isNotBlank()) {
                                Text(
                                    text = msg.text,
                                    color = if (msg.isUser) Color.White else NotionTextPrimary,
                                    fontSize = 14.sp,
                                    lineHeight = 20.sp
                                )
                            }

                            if (msg.scannedReceipt != null) {
                                val rec = msg.scannedReceipt
                                Spacer(Modifier.height(8.dp))
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(NotionBg)
                                        .border(1.dp, NotionBorder, RoundedCornerShape(8.dp))
                                        .padding(10.dp)
                                ) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(rec.title, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = NotionTextPrimary)
                                        Text(rec.category, fontSize = 11.sp, color = NotionGreenText, fontWeight = FontWeight.SemiBold)
                                    }
                                    if (rec.lineItems.isNotEmpty()) {
                                        HorizontalDivider(color = NotionBorder, modifier = Modifier.padding(vertical = 6.dp))
                                        rec.lineItems.forEach { item ->
                                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Text("• ${item.name}", fontSize = 12.sp, color = NotionTextPrimary, modifier = Modifier.weight(1f), maxLines = 1)
                                                Text("${formatter.format(item.price)} đ", fontSize = 12.sp, color = NotionTextPrimary)
                                            }
                                        }
                                    }
                                    HorizontalDivider(color = NotionBorder, modifier = Modifier.padding(vertical = 6.dp))
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Tổng:", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = NotionTextPrimary)
                                        Text("${formatter.format(rec.amount)} đ", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = NotionRedText)
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Button(
                                    onClick = { receiptToConfirm = rec },
                                    modifier = Modifier.fillMaxWidth().height(36.dp),
                                    contentPadding = PaddingValues(0.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = NotionAccent),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text("Lưu giao dịch", fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
            }

            if (viewModel.isThinking) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(4.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = NotionTextPrimary)
                        Spacer(Modifier.width(8.dp))
                        Text("Đang xử lý...", fontSize = 12.sp, color = NotionTextSecondary)
                    }
                }
            }
        }

        Column(modifier = Modifier.background(NotionCard)) {
            HorizontalDivider(color = NotionBorder)
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp)) {
                if (viewModel.pendingImageBitmap != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(NotionBg)
                            .border(1.dp, NotionBorder, RoundedCornerShape(8.dp))
                            .padding(6.dp)
                    ) {
                        Image(
                            bitmap = viewModel.pendingImageBitmap!!.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(38.dp).clip(RoundedCornerShape(6.dp))
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Đã đính kèm ảnh hóa đơn", fontSize = 12.sp, color = NotionTextPrimary, modifier = Modifier.weight(1f))
                        IconButton(onClick = { viewModel.clearPendingImage() }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Xóa", tint = NotionTextSecondary, modifier = Modifier.size(16.dp))
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { if (!viewModel.isThinking) cameraLauncher.launch(tempImageUri) }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.AddCircle, contentDescription = "Chụp", tint = NotionTextPrimary, modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = { if (!viewModel.isThinking) galleryLauncher.launch("image/*") }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.AccountBox, contentDescription = "Ảnh", tint = NotionTextPrimary, modifier = Modifier.size(20.dp))
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(NotionBg)
                            .border(1.dp, NotionBorder, RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (inputText.isEmpty()) {
                            Text("Nhập tin nhắn...", fontSize = 13.sp, color = NotionTextSecondary)
                        }
                        BasicTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            singleLine = true,
                            textStyle = TextStyle(fontSize = 14.sp, color = NotionTextPrimary),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Spacer(Modifier.width(6.dp))

                    IconButton(
                        onClick = {
                            if ((inputText.isNotBlank() || viewModel.pendingImageBitmap != null) && !viewModel.isThinking) {
                                viewModel.sendMessage(inputText)
                                inputText = ""
                            }
                        },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(Icons.Default.Send, contentDescription = "Gửi", tint = NotionTextPrimary, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }

    if (previewImage != null) {
        AlertDialog(
            onDismissRequest = { previewImage = null },
            containerColor = NotionCard,
            confirmButton = { TextButton(onClick = { previewImage = null }) { Text("Đóng", color = NotionTextPrimary) } },
            text = {
                Image(
                    bitmap = previewImage!!.asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                    contentScale = ContentScale.Fit
                )
            }
        )
    }

    if (receiptToConfirm != null) {
        val receipt = receiptToConfirm!!
        var editTitle by remember { mutableStateOf(receipt.title) }
        var editAmountDigits by remember { mutableStateOf(if (receipt.amount > 0) receipt.amount.toLong().toString() else "") }
        var editCategory by remember { mutableStateOf(receipt.category) }
        var expanded by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { receiptToConfirm = null },
            containerColor = NotionCard,
            title = { Text("Xác nhận lưu hóa đơn", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = editTitle, onValueChange = { editTitle = it }, label = { Text("Nội dung") }, singleLine = true)
                    OutlinedTextField(
                        value = editAmountDigits,
                        onValueChange = { raw -> editAmountDigits = raw.filter { it.isDigit() } },
                        label = { Text("Số tiền (VNĐ)") },
                        trailingIcon = { Text("VNĐ", fontSize = 12.sp, color = NotionTextSecondary, modifier = Modifier.padding(end = 12.dp)) },
                        visualTransformation = ThousandSeparatorTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
                        OutlinedTextField(
                            value = editCategory,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Mục chi") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                            modifier = Modifier.menuAnchor().fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                            uiState.jars.forEach { jar ->
                                DropdownMenuItem(text = { Text(jar.name) }, onClick = { editCategory = jar.name; expanded = false })
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val amount = editAmountDigits.toDoubleOrNull() ?: 0.0
                        if (editTitle.isNotBlank() && amount > 0) {
                            viewModel.addTransaction(editTitle, amount, "EXPENSE", editCategory)
                            Toast.makeText(context, "Đã lưu giao dịch!", Toast.LENGTH_SHORT).show()
                            receiptToConfirm = null
                            onSavedSuccess()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NotionAccent)
                ) { Text("Lưu") }
            },
            dismissButton = { TextButton(onClick = { receiptToConfirm = null }) { Text("Đóng", color = NotionTextSecondary) } }
        )
    }
}
@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.kiosksmc.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.kiosksmc.BuildConfig
import com.example.kiosksmc.R
import com.example.kiosksmc.data.*
import kotlinx.coroutines.launch

private val Ink = Color(0xFF0066E5)

@Composable
fun LockerApp(state: LockerUiState, actions: LockerActions) {
    var settings by remember { mutableStateOf(false) }
    var help by remember { mutableStateOf(false) }
    var cardDetails by remember { mutableStateOf<LockerCard?>(null) }
    var receipt by remember { mutableStateOf<CardOperation?>(null) }
    var confirmLogout by remember { mutableStateOf(false) }
    LaunchedEffect(state.authenticated) {
        if (!state.authenticated) { cardDetails = null; receipt = null; confirmLogout = false }
    }
    BackHandler(state.authenticated && state.destination != Destination.HOME && !settings && !help && cardDetails == null && receipt == null) { actions.navigate(Destination.HOME) }

    if (state.booting) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(24.dp)) {
                Brand(); CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 2.dp)
            }
        }
    } else if (!state.authenticated) {
        LoginScreen(state, actions, { settings = true }, { help = true })
    } else {
        Scaffold(modifier = Modifier.iosBackdrop(), containerColor = Color.Transparent, contentColor = MaterialTheme.colorScheme.onSurface,
            bottomBar = { FloatingTabBar(state.destination, actions::navigate) }) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).widthIn(max = 720.dp)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Brand(compact = true)
                    Spacer(Modifier.weight(1f))
                    FilledTonalIconButton(onClick = actions::refresh, enabled = !state.refreshing, modifier = Modifier.size(42.dp), colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = .85f), contentColor = MaterialTheme.colorScheme.primary)) {
                        if (state.refreshing) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        else Glyph(R.drawable.ic_refresh, "Làm mới dữ liệu")
                    }
                    Spacer(Modifier.width(10.dp))
                    Surface(onClick = { actions.navigate(Destination.PROFILE) }, shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                        Box(Modifier.size(42.dp), contentAlignment = Alignment.Center) { Text(initials(state.profile?.fullName.orEmpty()), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary) }
                    }
                }
                if (state.error != null) Notice(state.error, error = true, action = "Thử lại", onAction = actions::refresh)
                if (state.profile == null) {
                    EmptyPanel(R.drawable.ic_wifi, "Chưa tải được hồ sơ", "Kiểm tra kết nối với máy chủ rồi thử lại.", "Làm mới", actions::refresh)
                    TextButton(onClick = { settings = true }, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Cài đặt kết nối") }
                    TextButton(onClick = actions::logout, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Đăng xuất") }
                } else Box(Modifier.weight(1f)) { when (state.destination) {
                    Destination.HOME -> HomeScreen(state, actions, { help = true }, { cardDetails = it }, { receipt = it })
                    Destination.CARDS -> CardsScreen(state, actions, { cardDetails = it })
                    Destination.HISTORY -> HistoryScreen(state, actions, { receipt = it })
                    Destination.PROFILE -> ProfileScreen(state, { settings = true }, { help = true }, { confirmLogout = true })
                } }
            }
        }
    }
    if (settings) ServerDialog(state, onDismiss = { settings = false }, onSave = { address -> actions.changeServer(address); settings = false })
    if (help) AlertDialog(onDismissRequest = { help = false }, icon = { Glyph(R.drawable.ic_shield) }, title = { Text("Thẻ là trung tâm") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Ứng dụng giúp bạn theo dõi thẻ, số dư đã đồng bộ và lịch sử giao dịch bằng tài khoản được quản trị viên cấp.")
            Text("Bạn có thể thanh toán nạp tiền qua ZaloPay trên app. Sau đó mang đúng thẻ đến trạm và xác minh PIN để nhận tiền vào chip. Đổi PIN, ảnh hoặc thông tin thẻ thực hiện tại trạm.")
            Text("Mật khẩu đăng nhập ứng dụng khác với PIN thẻ. App không yêu cầu nhập PIN và không lưu khóa mật mã của thẻ.")
            Text("Nếu mất thẻ hoặc thẻ bị khóa, liên hệ quản trị viên tại trạm.")
        }
    }, confirmButton = { TextButton(onClick = { help = false }) { Text("Đã hiểu") } })
    cardDetails?.takeIf { state.authenticated }?.let { card -> ModalBottomSheet(onDismissRequest = { cardDetails = null }) {
        CardDetails(card, state.balanceVisible)
    } }
    receipt?.takeIf { state.authenticated }?.let { operation -> ModalBottomSheet(onDismissRequest = { receipt = null }) {
        ReceiptDetails(operation, state.selectedCardId.orEmpty(), state.balanceVisible)
    } }
    if (confirmLogout) AlertDialog(onDismissRequest = { confirmLogout = false }, title = { Text("Đăng xuất tài khoản?") }, text = { Text("Phiên đăng nhập trên thiết bị này sẽ được xóa.") }, confirmButton = {
        TextButton(onClick = { confirmLogout = false; actions.logout() }) { Text("Đăng xuất") }
    }, dismissButton = { TextButton(onClick = { confirmLogout = false }) { Text("Ở lại") } })
}

@Composable
private fun LoginScreen(state: LockerUiState, actions: LockerActions, settings: () -> Unit, help: () -> Unit) {
    var username by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var remember by rememberSaveable { mutableStateOf(true) }
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val submit = { if (!state.submitting) { focus.clearFocus(); keyboard?.hide(); actions.login(username.trim(), password, remember) } }
    Scaffold(modifier = Modifier.iosBackdrop(), containerColor = Color.Transparent, contentColor = MaterialTheme.colorScheme.onSurface) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding).imePadding(), contentPadding = PaddingValues(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            item { Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Brand(); Spacer(Modifier.weight(1f)); IconButton(onClick = settings, enabled = !state.submitting) { Glyph(R.drawable.ic_settings, "Cài đặt máy chủ") } } }
            item { LoginHero() }
            item { Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) { Text("Chiếc thẻ nhỏ.\nMọi thứ trong tầm tay.", style = MaterialTheme.typography.headlineLarge); Text("Đăng nhập để theo dõi ví và hoạt động của thẻ.", color = MaterialTheme.colorScheme.onSurfaceVariant) } }
            item { TextField(value = username, onValueChange = { username = it.take(100) }, label = { Text("Tên đăng nhập") }, leadingIcon = { Glyph(R.drawable.ic_user) }, singleLine = true, enabled = !state.submitting, keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Next), shape = RoundedCornerShape(22.dp), colors = loginFieldColors(), modifier = Modifier.fillMaxWidth()) }
            item { TextField(value = password, onValueChange = { password = it.take(256) }, label = { Text("Mật khẩu ứng dụng") }, leadingIcon = { Glyph(R.drawable.ic_lock) }, singleLine = true, enabled = !state.submitting, visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(), trailingIcon = { IconButton(onClick = { showPassword = !showPassword }) { Glyph(if(showPassword) R.drawable.ic_eye_off else R.drawable.ic_eye, if(showPassword) "Ẩn mật khẩu" else "Hiện mật khẩu") } }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { submit() }), shape = RoundedCornerShape(22.dp), colors = loginFieldColors(), modifier = Modifier.fillMaxWidth()) }
            item { Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Switch(checked = remember, onCheckedChange = { remember = it }, enabled = !state.submitting, modifier = Modifier.height(44.dp)); Spacer(Modifier.width(10.dp)); Text("Ghi nhớ đăng nhập", style = MaterialTheme.typography.bodySmall); Spacer(Modifier.weight(1f)); TextButton(onClick = help) { Text("Trợ giúp") } } }
            state.loginError?.let { item { Notice(it, error = true) } }
            item { Button(onClick = submit, enabled = !state.submitting && username.isNotBlank() && password.isNotEmpty(), modifier = Modifier.fillMaxWidth().height(56.dp), shape = CircleShape) {
                if (state.submitting) { CircularProgressIndicator(Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp); Spacer(Modifier.width(12.dp)) }; Text(if(state.submitting) "Đang kết nối…" else "Đăng nhập", style = MaterialTheme.typography.titleMedium)
            } }
            item { Text("Tài khoản được quản trị viên cấp.\nMật khẩu ứng dụng khác PIN thẻ.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth()) }
            item { TextButton(onClick = settings, enabled = !state.submitting) { Glyph(R.drawable.ic_cloud, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(8.dp)); Text("Kết nối máy chủ", style = MaterialTheme.typography.labelMedium) } }
        }
    }
}

@Composable
private fun HomeScreen(state: LockerUiState, actions: LockerActions, help: () -> Unit, details: (LockerCard) -> Unit, receipt: (CardOperation) -> Unit) {
    LazyColumn(contentPadding = PaddingValues(start = 22.dp, end = 22.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        item { Column(verticalArrangement = Arrangement.spacedBy(5.dp)) { Text("Xin chào, ${state.profile?.fullName?.trim()?.substringAfterLast(' ')}", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant); Text("Ví của bạn", style = MaterialTheme.typography.headlineLarge) } }
        if (state.cards.isNotEmpty()) {
            if (state.cards.size > 1) item { CardSelector(state, actions) }
            state.selectedCard?.let { card ->
                item { WalletCard(card, state.balanceVisible, actions::toggleBalance, { details(card) }) }
                item { SyncNote(card) }
                item { TopupPanel(state, actions) }
            }
            item { Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                QuickAction("Thẻ của tôi", R.drawable.ic_cards, Modifier.weight(1f)) { actions.navigate(Destination.CARDS) }
                QuickAction("Lịch sử", R.drawable.ic_history, Modifier.weight(1f)) { actions.navigate(Destination.HISTORY) }
                QuickAction("Hướng dẫn", R.drawable.ic_shield, Modifier.weight(1f), help)
            } }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionTitle("Dòng tiền", "${state.operations.size}/${state.totalOperations} hoạt động đã tải")
                    val deltas = state.operations.mapNotNull { it.confirmedDelta }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        MoneyMetric("Tiền vào", deltas.filter { it > 0 }.sum(), true, state.balanceVisible, Modifier.weight(1f))
                        MoneyMetric("Tiền ra", -deltas.filter { it < 0 }.sum(), false, state.balanceVisible, Modifier.weight(1f))
                    }
                    Text("Chỉ tính giao dịch thành công trong các hoạt động đã tải của thẻ đang chọn.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item { Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) { Text("Hoạt động gần đây", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f)); TextButton(onClick = { actions.navigate(Destination.HISTORY) }) { Text("Xem tất cả") } } }
            if (state.historyError != null) item { Notice(state.historyError, error = true, action = "Thử lại", onAction = actions::refresh) }
            if (state.operations.isEmpty() && state.historyError == null) item { SmallEmpty(if(state.refreshing || state.loadingMore) "Đang tải hoạt động…" else "Thẻ chưa có hoạt động được ghi nhận.") }
            items(state.operations.take(4), key = { it.id }) { operation -> OperationRow(operation, state.balanceVisible) { receipt(operation) } }
        } else item { EmptyPanel(R.drawable.ic_cards, "Sẵn sàng cho chiếc thẻ đầu tiên", "Hồ sơ của bạn đã được liên kết. Liên hệ quản trị viên để được cấp và kích hoạt thẻ.") }
        item { Surface(onClick = help, shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.primaryContainer) { Row(Modifier.padding(18.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Glyph(R.drawable.ic_shield, tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) { Text("An toàn từ chính chiếc thẻ", style = MaterialTheme.typography.titleMedium); Text("Nạp tiền và thay đổi thông tin trên thẻ tại trạm với xác minh PIN.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }; Glyph(R.drawable.ic_chevron)
        } } }
    }
}

@Composable
private fun CardsScreen(state: LockerUiState, actions: LockerActions, details: (LockerCard) -> Unit) {
    LazyColumn(contentPadding = PaddingValues(start = 22.dp, end = 22.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        item { SectionTitle("Thẻ của tôi", "${state.cards.size} thẻ liên kết với hồ sơ của bạn", large = true) }
        if (state.cards.isEmpty()) item { EmptyPanel(R.drawable.ic_cards, "Chưa có thẻ", "Quản trị viên sẽ cấp thẻ cho hồ sơ của bạn tại trạm.") }
        items(state.cards, key = { it.id }) { card ->
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                WalletCard(card, state.balanceVisible, actions::toggleBalance, { actions.selectCard(card.id); details(card) })
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (state.selectedCardId == card.id) "Thẻ đang xem" else "", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                    TextButton(onClick = { actions.selectCard(card.id); actions.navigate(Destination.HISTORY) }) { Text("Xem lịch sử"); Glyph(R.drawable.ic_chevron, modifier = Modifier.size(18.dp)) }
                }
            }
        }
        item { Notice("Trạng thái và số dư phản ánh lần đồng bộ gần nhất. PIN bị khóa trên chip cần được kiểm tra bằng thẻ tại trạm.") }
    }
}

@Composable
private fun HistoryScreen(state: LockerUiState, actions: LockerActions, receipt: (CardOperation) -> Unit) {
    LazyColumn(contentPadding = PaddingValues(start = 22.dp, end = 22.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { SectionTitle("Lịch sử hoạt động", "Theo dõi từng giao dịch của thẻ", large = true) }
        if (state.cards.isEmpty()) item { EmptyPanel(R.drawable.ic_history, "Chưa có lịch sử", "Bạn cần có thẻ được liên kết với hồ sơ trước.") }
        else {
            item { CardSelector(state, actions) }
            item { Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { HistoryFilter.entries.forEach { filter -> IosPill(filter.title, state.filter == filter, { actions.setFilter(filter) }) } } }
            item { Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Text("Đã tải ${state.operations.size}/${state.totalOperations} hoạt động", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f)); IconButton(onClick = actions::toggleBalance) { Glyph(if(state.balanceVisible) R.drawable.ic_eye else R.drawable.ic_eye_off, if(state.balanceVisible) "Ẩn số tiền" else "Hiện số tiền") } } }
            state.historyError?.let { item { Notice(it, error = true, action = "Thử lại", onAction = actions::refresh) } }
            val groups = state.visibleOperations.groupBy { displayDate(it.createdAt) }
            if (groups.isEmpty()) item { SmallEmpty(if(state.loadingMore || state.refreshing) "Đang tải lịch sử…" else "Chưa có hoạt động phù hợp trong dữ liệu đã tải.") }
            groups.forEach { (date, operations) ->
                item(key = "date-$date") { Text(date, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                items(operations, key = { it.id }) { operation -> OperationRow(operation, state.balanceVisible) { receipt(operation) } }
            }
            if (state.page + 1 < state.totalPages) item { OutlinedButton(onClick = actions::loadMore, enabled = !state.loadingMore && !state.refreshing, modifier = Modifier.fillMaxWidth()) { if(state.loadingMore) { CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp); Spacer(Modifier.width(8.dp)) }; Text("Tải thêm hoạt động") } }
            item { Text("Bộ lọc áp dụng cho các hoạt động đã tải. Giao dịch đang xử lý hoặc chờ đối soát chưa được tính vào biến động số dư thành công.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

@Composable
private fun ProfileScreen(state: LockerUiState, settings: () -> Unit, help: () -> Unit, logout: () -> Unit) {
    val profile = state.profile ?: return
    LazyColumn(contentPadding = PaddingValues(start = 22.dp, end = 22.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        item { Text("Tài khoản", style = MaterialTheme.typography.headlineLarge) }
        item { IosPanel { Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(Modifier.size(64.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) { Text(initials(profile.fullName), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) { Text(profile.fullName, style = MaterialTheme.typography.titleLarge); Text("@${profile.username}", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium) }
        } } }
        item { SectionTitle("Hồ sơ tài khoản", "Thông tin hồ sơ liên kết, tách biệt với dữ liệu trên chip") }
        item { IosPanel { Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(17.dp)) {
            Detail("Mã hồ sơ", profile.code); Detail("Họ và tên", profile.fullName); Detail("Ngày sinh", birthDate(profile.dateOfBirth)); Detail("Quê quán", profile.hometown); Detail("Điện thoại", profile.phone); Detail("Email", profile.email)
        } } }
        item { Notice("Để sửa thông tin trên thẻ, hãy quẹt thẻ và xác minh PIN tại trạm. Thông tin hồ sơ tài khoản do quản trị viên quản lý.") }
        item { IosPanel { Column {
            MenuRow(R.drawable.ic_cloud, "Kết nối máy chủ", "Cấu hình địa chỉ dịch vụ", settings)
            HorizontalDivider(Modifier.padding(horizontal = 18.dp), color = MaterialTheme.colorScheme.outlineVariant)
            MenuRow(R.drawable.ic_shield, "Sử dụng thẻ an toàn", "PIN, giao dịch và cập nhật thông tin", help)
        } } }
        item { OutlinedButton(onClick = logout, modifier = Modifier.fillMaxWidth().height(52.dp), colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Glyph(R.drawable.ic_logout); Spacer(Modifier.width(8.dp)); Text("Đăng xuất") } }
        item { Text("KOS Smart Locker · ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
private fun WalletCard(card: LockerCard, visible: Boolean, toggle: () -> Unit, details: () -> Unit) {
    MemberCard(card, visible, toggleBalance = toggle, openDetails = details)
}

@Composable
private fun CardSelector(state: LockerUiState, actions: LockerActions) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        state.cards.forEach { card -> IosPill(card.id, state.selectedCardId == card.id, { actions.selectCard(card.id) }, R.drawable.ic_cards) }
    }
}

@Composable
private fun IosPill(label: String, selected: Boolean, click: () -> Unit, @DrawableRes icon: Int? = null) {
    Surface(onClick = click, shape = CircleShape, modifier = Modifier.semantics { this.selected = selected },
        color = if(selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface.copy(alpha = .85f),
        contentColor = if(selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        border = BorderStroke(1.dp, if(selected) MaterialTheme.colorScheme.primary.copy(alpha = .3f) else MaterialTheme.colorScheme.outlineVariant)) {
        Row(Modifier.heightIn(min = 44.dp).padding(horizontal = 15.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            if(icon != null) Glyph(icon, modifier = Modifier.size(17.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

@Composable
private fun SyncNote(card: LockerCard) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Glyph(R.drawable.ic_cloud, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant); Text("Đồng bộ từ thẻ: ${displayTime(card.lastSyncedAt)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
}

@Composable
private fun QuickAction(label: String, @DrawableRes icon: Int, modifier: Modifier = Modifier, click: () -> Unit) {
    IosPanel(modifier, click) {
        Column(Modifier.padding(vertical = 16.dp, horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(43.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                Glyph(icon, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            }
            Text(label, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun MoneyMetric(label: String, amount: Long, incoming: Boolean, visible: Boolean, modifier: Modifier = Modifier) {
    IosPanel(modifier) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Box(Modifier.size(26.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                    Glyph(if(incoming) R.drawable.ic_arrow_down else R.drawable.ic_arrow_up, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                }
                Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(if(visible) money(amount) else "••••••", style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun OperationRow(operation: CardOperation, visible: Boolean, click: () -> Unit) {
    val incoming = (operation.confirmedDelta ?: 0) > 0
    val success = operation.status == "SUCCEEDED"
    val color = if (!success) MaterialTheme.colorScheme.onSurfaceVariant else if (incoming) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface
    Surface(onClick = click, shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = .94f), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .6f))) { Row(Modifier.fillMaxWidth().padding(17.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(if(incoming) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) { Glyph(if(!operation.financial) R.drawable.ic_shield else if(incoming) R.drawable.ic_arrow_down else R.drawable.ic_arrow_up, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(21.dp)) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) { Text(operationLabel(operation.type), style = MaterialTheme.typography.titleSmall); Text(displayTime(operation.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant); if (!success) Text(operationStatus(operation.status), style = MaterialTheme.typography.labelSmall, color = if(operation.status == "FAILED") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary) }
        if (operation.financial) Text(operationAmount(operation, visible), style = MaterialTheme.typography.labelLarge, color = color, maxLines = 1)
        else Glyph(R.drawable.ic_chevron, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    } }
}

@Composable
private fun CardDetails(card: LockerCard, visible: Boolean) {
    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    LazyColumn(contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(17.dp)) {
        item { SectionTitle("Chi tiết thẻ", if(card.deletedAt != null) "Thẻ đã lưu trữ" else lifecycleLabel(card.lifecycle), large = true) }
        item { Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Detail("Mã thẻ", card.id) }; IconButton(onClick = { scope.launch { clipboard.setClipEntry(ClipEntry(android.content.ClipData.newPlainText("Mã thẻ", card.id))); Toast.makeText(context, "Đã sao chép mã thẻ", Toast.LENGTH_SHORT).show() } }) { Glyph(R.drawable.ic_copy, "Sao chép mã thẻ") } } }
        item { Detail("Số dư đồng bộ", if(visible) money(card.balance) else "••••••") }
        item { SyncNote(card) }
        item { HorizontalDivider() }
        item { Text("Thông tin thẻ đã đồng bộ", style = MaterialTheme.typography.titleMedium) }
        item { Detail("Họ và tên", card.holderName) }; item { Detail("Ngày sinh", birthDate(card.dateOfBirth)) }; item { Detail("Quê quán", card.hometown) }; item { Detail("Điện thoại", card.phone) }; item { Detail("Email", card.email) }
        item { Detail("Mã hồ sơ liên kết", card.profileCode) }
        item { Notice("Dữ liệu trên chip là dữ liệu chính. Để đọc trạng thái PIN hoặc cập nhật thông tin, sử dụng thẻ thật và xác minh PIN tại trạm.") }
    }
}

@Composable
private fun ReceiptDetails(operation: CardOperation, cardId: String, visible: Boolean) {
    LazyColumn(contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        item { SectionTitle(operationLabel(operation.type), operationStatus(operation.status), large = true) }
        if (operation.financial) item { Text(operationAmount(operation, visible), style = MaterialTheme.typography.headlineLarge, color = if(operation.status == "SUCCEEDED" && (operation.confirmedDelta ?: 0) > 0) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface) }
        item { HorizontalDivider() }
        item { SelectionContainer { Detail("Mã giao dịch", operation.id) } }; item { Detail("Mã thẻ", cardId) }; item { Detail("Thời gian tạo", displayTime(operation.createdAt)) }; operation.completedAt?.let { item { Detail("Thời gian hoàn tất", displayTime(it)) } }
        if (operation.financial) {
            item { Detail("Số dư trước giao dịch", if(visible) money(operation.beforeBalance) else "••••••") }
            item { Detail("Số dư sau giao dịch", if(visible) money(operation.afterBalance) else "••••••") }
        }
        if(operation.status != "SUCCEEDED") item { Notice("${operationStatus(operation.status)}. Số tiền hiển thị chưa được ghi nhận là biến động thành công của ví.") }
    }
}

@Composable
private fun ServerDialog(state: LockerUiState, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var address by remember { mutableStateOf(state.serverUrl) }
    var validation by remember { mutableStateOf<String?>(null) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Kết nối máy chủ") }, text = { Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(if(state.authenticated) "Đổi máy chủ sẽ đăng xuất tài khoản hiện tại." else "Nhập địa chỉ dịch vụ Smart Locker của bạn.")
        OutlinedTextField(value = address, onValueChange = { address = it; validation = null }, label = { Text("Địa chỉ máy chủ") }, placeholder = { Text("https://locker.example.com/") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri), singleLine = true, isError = validation != null, supportingText = { validation?.let { Text(it) } }, modifier = Modifier.fillMaxWidth())
        if (BuildConfig.DEBUG) Text("Android Emulator: http://10.0.2.2:7816/\nThiết bị thật: dùng địa chỉ máy chủ trong mạng nội bộ hoặc kết nối USB theo README.", style = MaterialTheme.typography.bodySmall)
        else Text("Bản phát hành yêu cầu HTTPS.", style = MaterialTheme.typography.bodySmall)
    } }, confirmButton = { TextButton(onClick = { try { onSave(ServerAddress.normalize(address, BuildConfig.DEBUG)) } catch (e: IllegalArgumentException) { validation = e.message } }, enabled = !state.submitting) { Text("Lưu kết nối") } }, dismissButton = { TextButton(onClick = onDismiss) { Text("Hủy") } })
}

@Composable
private fun LoginHero() {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        MemberCard(modifier = Modifier.widthIn(max = 310.dp))
    }
}

@Composable
private fun loginFieldColors() = TextFieldDefaults.colors(
    focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = .96f),
    unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = .85f),
    disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
    disabledIndicatorColor = Color.Transparent,
    focusedLeadingIconColor = MaterialTheme.colorScheme.primary,
    unfocusedLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant
)

@Composable
private fun Brand(compact: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(if(compact) 34.dp else 38.dp).clip(RoundedCornerShape(12.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF39A3FF), Ink))), contentAlignment = Alignment.Center) {
            Glyph(R.drawable.ic_cards, tint = Color.White, modifier = Modifier.size(if(compact) 19.dp else 22.dp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text("KOS", style = MaterialTheme.typography.titleMedium, letterSpacing = 1.sp, fontWeight = FontWeight.Bold)
            if(!compact) Text("Smart Locker", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SectionTitle(title: String, subtitle: String? = null, large: Boolean = false) { Column(verticalArrangement = Arrangement.spacedBy(6.dp)) { Text(title, style = if(large) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.titleLarge); if(!subtitle.isNullOrBlank()) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) } }

@Composable
private fun Detail(label: String, value: String) { Column(verticalArrangement = Arrangement.spacedBy(5.dp)) { Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant); Text(value.ifBlank { "Chưa có thông tin" }, style = MaterialTheme.typography.bodyLarge) } }

@Composable
private fun MenuRow(@DrawableRes icon: Int, title: String, subtitle: String, click: () -> Unit) { Row(Modifier.fillMaxWidth().clickable(onClick = click).padding(18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) { Glyph(icon, tint = MaterialTheme.colorScheme.primary); Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) { Text(title, style = MaterialTheme.typography.titleMedium); Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }; Glyph(R.drawable.ic_chevron, modifier = Modifier.size(18.dp)) } }

@Composable
private fun Notice(text: String, error: Boolean = false, action: String? = null, onAction: () -> Unit = {}) { Surface(shape = RoundedCornerShape(16.dp), color = if(error) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) { Row(Modifier.padding(14.dp), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) { Glyph(R.drawable.ic_info, tint = if(error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp)); Column(Modifier.weight(1f)) { Text(text, style = MaterialTheme.typography.bodySmall, color = if(error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant); if(action != null) TextButton(onClick = onAction, contentPadding = PaddingValues(top = 6.dp)) { Text(action) } } } } }

@Composable
private fun EmptyPanel(@DrawableRes icon: Int, title: String, description: String, button: String? = null, click: () -> Unit = {}) { Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) { Column(Modifier.padding(26.dp), verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally) { Box(Modifier.size(64.dp).clip(RoundedCornerShape(22.dp)).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) { Glyph(icon, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp)) }; Text(title, style = MaterialTheme.typography.titleLarge); Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant); if(button != null) Button(onClick = click) { Text(button) } } } }

@Composable
private fun SmallEmpty(text: String) { Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) { Text(text, Modifier.padding(22.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium) } }

@Composable
private fun Glyph(@DrawableRes icon: Int, description: String? = null, modifier: Modifier = Modifier.size(24.dp), tint: Color = LocalContentColor.current) { Icon(painterResource(icon), contentDescription = description, modifier = modifier, tint = tint) }

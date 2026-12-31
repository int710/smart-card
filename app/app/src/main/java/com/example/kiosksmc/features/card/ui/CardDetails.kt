@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.kiosksmc.features.card.ui

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.kiosksmc.R
import com.example.kiosksmc.core.designsystem.Detail
import com.example.kiosksmc.core.designsystem.Glyph
import com.example.kiosksmc.core.designsystem.Notice
import com.example.kiosksmc.core.designsystem.SectionTitle
import com.example.kiosksmc.core.ui.birthDate
import com.example.kiosksmc.core.ui.money
import com.example.kiosksmc.features.card.domain.LockerCard
import kotlinx.coroutines.launch

@Composable
internal fun CardDetails(card: LockerCard, visible: Boolean) {
    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    LazyColumn(
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(17.dp),
    ) {
        item {
            SectionTitle(
                "Chi tiết thẻ",
                if (card.deletedAt != null) "Thẻ đã lưu trữ" else lifecycleLabel(card.lifecycle),
                large = true,
            )
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Detail("Mã thẻ", card.id) }
                IconButton(
                    onClick = {
                        scope.launch {
                            clipboard.setClipEntry(
                                ClipEntry(android.content.ClipData.newPlainText("Mã thẻ", card.id))
                            )
                            Toast.makeText(context, "Đã sao chép mã thẻ", Toast.LENGTH_SHORT).show()
                        }
                    }
                ) {
                    Glyph(R.drawable.ic_copy, "Sao chép mã thẻ")
                }
            }
        }
        item { Detail("Số dư đồng bộ", if (visible) money(card.balance) else "••••••") }
        item { SyncNote(card) }
        item { HorizontalDivider() }
        item { Text("Thông tin thẻ đã đồng bộ", style = MaterialTheme.typography.titleMedium) }
        item { CardPhoto(card.photoBase64, Modifier.size(96.dp).clip(MaterialTheme.shapes.medium)) }
        item { Detail("Họ và tên", card.holderName) }
        item { Detail("Ngày sinh", birthDate(card.dateOfBirth)) }
        item { CardContacts(card) }
        item { Detail("Mã hồ sơ liên kết", card.profileCode) }
        item {
            Notice(
                "Dữ liệu trên chip là dữ liệu chính. Để đọc trạng thái PIN hoặc cập nhật thông tin, sử dụng thẻ thật và xác minh PIN tại trạm."
            )
        }
    }
}

@Composable
internal fun CardContacts(card: LockerCard) {
    Column(verticalArrangement = Arrangement.spacedBy(17.dp)) {
        Detail("Quê quán", card.hometown)
        Detail("Điện thoại", card.phone)
        Detail("Email", card.email)
    }
}

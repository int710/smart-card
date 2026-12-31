@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.kiosksmc.features.user.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.example.kiosksmc.BuildConfig
import com.example.kiosksmc.R
import com.example.kiosksmc.app.contract.LockerUiState
import com.example.kiosksmc.core.designsystem.Detail
import com.example.kiosksmc.core.designsystem.Glyph
import com.example.kiosksmc.core.designsystem.IosPanel
import com.example.kiosksmc.core.designsystem.MenuRow
import com.example.kiosksmc.core.designsystem.Notice
import com.example.kiosksmc.core.designsystem.SectionTitle
import com.example.kiosksmc.core.ui.birthDate
import com.example.kiosksmc.core.ui.initials
import com.example.kiosksmc.features.card.ui.CardContacts
import com.example.kiosksmc.features.card.ui.CardPhoto

@Composable
internal fun ProfileScreen(
    state: LockerUiState,
    settings: () -> Unit,
    help: () -> Unit,
    logout: () -> Unit,
) {
    val profile = state.profile ?: return
    LazyColumn(
        contentPadding = PaddingValues(start = 22.dp, end = 22.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item { Text("Tài khoản", style = MaterialTheme.typography.headlineLarge) }
        item {
            IosPanel {
                Row(
                    Modifier.fillMaxWidth().padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Box(
                        Modifier.size(64.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        CardPhoto(state.selectedCard?.photoBase64, Modifier.fillMaxSize()) {
                            Text(
                                initials(profile.fullName),
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(profile.fullName, style = MaterialTheme.typography.titleLarge)
                        Text(
                            "@${profile.username}",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }
        state.selectedCard?.let { card ->
            item { SectionTitle("Thông tin thẻ đã đồng bộ", card.id) }
            item {
                IosPanel {
                    Column(Modifier.fillMaxWidth().padding(18.dp)) { CardContacts(card) }
                }
            }
        }
        item {
            SectionTitle(
                "Hồ sơ tài khoản",
                "Thông tin hồ sơ liên kết, tách biệt với dữ liệu trên chip",
            )
        }
        item {
            IosPanel {
                Column(
                    Modifier.fillMaxWidth().padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(17.dp),
                ) {
                    Detail("Mã hồ sơ", profile.code)
                    Detail("Họ và tên", profile.fullName)
                    Detail("Ngày sinh", birthDate(profile.dateOfBirth))
                    Detail("Quê quán", profile.hometown)
                    Detail("Điện thoại", profile.phone)
                    Detail("Email", profile.email)
                }
            }
        }
        item {
            Notice(
                "Để sửa thông tin trên thẻ, hãy quẹt thẻ và xác minh PIN tại trạm. Thông tin hồ sơ tài khoản do quản trị viên quản lý."
            )
        }
        item {
            IosPanel {
                Column {
                    MenuRow(
                        R.drawable.ic_cloud,
                        "Kết nối máy chủ",
                        "Cấu hình địa chỉ dịch vụ",
                        settings,
                    )
                    HorizontalDivider(
                        Modifier.padding(horizontal = 18.dp),
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                    MenuRow(
                        R.drawable.ic_shield,
                        "Sử dụng thẻ an toàn",
                        "PIN, giao dịch và cập nhật thông tin",
                        help,
                    )
                }
            }
        }
        item {
            OutlinedButton(
                onClick = logout,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                colors =
                    ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
            ) {
                Glyph(R.drawable.ic_logout)
                Spacer(Modifier.width(8.dp))
                Text("Đăng xuất")
            }
        }
        item {
            Text(
                "KOS Smart Locker · ${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

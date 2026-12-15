package com.goldensales.app.ui.more

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.goldensales.app.data.UserDto
import com.goldensales.app.ui.components.InfoCard
import com.goldensales.app.ui.components.LabelValue
import com.goldensales.app.ui.components.ScreenHeader
import com.goldensales.app.ui.components.prettyEnum
import com.goldensales.app.ui.theme.DangerRed

@Composable
fun MoreScreen(
    user: UserDto,
    onDebtsClick: () -> Unit,
    onUsersClick: () -> Unit,
    onSignOut: () -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("More")
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            InfoCard {
                Text(user.name, fontWeight = FontWeight.SemiBold)
                LabelValue("Email", user.email)
                LabelValue("Role", prettyEnum(user.role))
            }
            if (user.isAdmin) {
                OutlinedButton(onClick = onDebtsClick, modifier = Modifier.fillMaxWidth()) {
                    Text("Customer balances")
                }
                OutlinedButton(onClick = onUsersClick, modifier = Modifier.fillMaxWidth()) {
                    Text("Manage users")
                }
            }
            OutlinedButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth()) {
                Text("Sign out", color = DangerRed)
            }
        }
    }
}

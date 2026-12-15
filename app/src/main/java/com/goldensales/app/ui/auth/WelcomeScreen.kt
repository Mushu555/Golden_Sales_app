package com.goldensales.app.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goldensales.app.ui.theme.DarkGreen
import com.goldensales.app.ui.theme.Gold
import com.goldensales.app.ui.theme.MutedText

@Composable
fun BrandBanner() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(110.dp)
            .background(DarkGreen, RoundedCornerShape(20.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = "GOLDEN SALES", color = Gold, fontSize = 27.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun WelcomeScreen(onGetStartedClick: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        BrandBanner()
        Spacer(Modifier.height(32.dp))
        Text(
            text = "Manage products, customers, sales and payments in one place.",
            style = MaterialTheme.typography.titleMedium,
            color = MutedText,
        )
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = onGetStartedClick,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(12.dp),
        ) {
            Text("Get Started")
        }
    }
}

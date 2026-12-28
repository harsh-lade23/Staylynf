package com.nuvi.staylynf.owner.ui.rooms

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvi.staylynf.core.designsystem.component.CapturedPhotoThumbnail
import com.nuvi.staylynf.core.designsystem.component.StayLynfOutlinedButton
import com.nuvi.staylynf.core.designsystem.component.StayLynfPrimaryButton
import com.nuvi.staylynf.core.designsystem.component.StayLynfTextField
import com.nuvi.staylynf.core.designsystem.component.rememberStayLynfPhotoCapture
import com.nuvi.staylynf.core.designsystem.theme.StayLynfTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Figma Frames `1:679` (Add Tenant) & `1:770` (Tenant Added & 6-Digit Invite Code Sheet).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddTenantScreen(
    roomNumber: String,
    bedLabel: String,
    defaultMonthlyRent: Double,
    onBack: () -> Unit,
    onSaveTenant: (
        tenantName: String,
        tenantPhone: String,
        moveInDate: String,
        monthlyRent: Double,
        securityDeposit: Double,
        noticePeriodDays: Int,
        kycPhotoUri: String?,
    ) -> String,
    onDoneAfterInvite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val todayDate = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    var fullName by rememberSaveable { mutableStateOf("") }
    var phoneDigits by rememberSaveable { mutableStateOf("") }
    var moveInDate by rememberSaveable { mutableStateOf(todayDate) }
    var noticeDays by rememberSaveable { mutableStateOf(30) }
    var rentText by rememberSaveable { mutableStateOf(defaultMonthlyRent.toInt().toString()) }
    var depositText by rememberSaveable { mutableStateOf(defaultMonthlyRent.toInt().toString()) }
    var nameError by rememberSaveable { mutableStateOf<String?>(null) }
    var phoneError by rememberSaveable { mutableStateOf<String?>(null) }
    var showNoticeDropdown by remember { mutableStateOf(false) }

    var kycPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var kycError by remember { mutableStateOf<String?>(null) }
    val kycPhotoCapture = rememberStayLynfPhotoCapture(
        title = "Tenant KYC Document",
        onPhotoSelected = { uri ->
            kycPhotoUri = uri
            kycError = null
        },
        onError = { err -> kycError = err },
    )

    var generatedInviteCode by rememberSaveable { mutableStateOf<String?>(null) }
    var copiedFeedback by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .statusBarsPadding(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                    Text(
                        text = "Add Tenant • $roomNumber ($bedLabel)",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                HorizontalDivider(thickness = 1.dp, color = StayLynfTheme.semanticColors.cardBorder)
            }
        },
        bottomBar = {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 2.dp,
            ) {
                Column(modifier = Modifier.navigationBarsPadding().imePadding()) {
                    HorizontalDivider(thickness = 1.dp, color = StayLynfTheme.semanticColors.cardBorder)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        StayLynfPrimaryButton(
                            text = "Save Tenant & Generate Invite Code",
                            onClick = {
                                val nErr = if (fullName.trim().length < 2) "Enter tenant full name" else null
                                val pErr = if (phoneDigits.length != 10) "Enter 10-digit mobile number" else null
                                if (nErr != null || pErr != null) {
                                    nameError = nErr
                                    phoneError = pErr
                                    return@StayLynfPrimaryButton
                                }
                                generatedInviteCode = onSaveTenant(
                                    fullName.trim(),
                                    "+91$phoneDigits",
                                    moveInDate,
                                    rentText.toDoubleOrNull() ?: defaultMonthlyRent,
                                    depositText.toDoubleOrNull() ?: defaultMonthlyRent,
                                    noticeDays,
                                    kycPhotoUri?.toString(),
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Main Form Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, StayLynfTheme.semanticColors.cardBorder),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    StayLynfTextField(
                        value = fullName,
                        onValueChange = {
                            fullName = it
                            nameError = null
                        },
                        label = "Full Name",
                        placeholder = "e.g., Aarav Sharma",
                        errorText = nameError,
                    )

                    // Mobile Number with +91 split box
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Mobile Number", style = MaterialTheme.typography.labelLarge)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(
                                    1.dp,
                                    if (phoneError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant,
                                    RoundedCornerShape(12.dp),
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .padding(horizontal = 14.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("+91", style = MaterialTheme.typography.titleMedium)
                            }
                            VerticalDivider(color = StayLynfTheme.semanticColors.cardBorder)
                            BasicTextField(
                                value = phoneDigits,
                                onValueChange = {
                                    phoneDigits = it.filter(Char::isDigit).take(10)
                                    phoneError = null
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 14.dp),
                                decorationBox = { inner ->
                                    if (phoneDigits.isEmpty()) {
                                        Text(
                                            "10-digit mobile number",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    inner()
                                },
                            )
                        }
                        if (phoneError != null) {
                            Text(phoneError.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                    }

                    // Move-in Date & Notice Period
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        StayLynfTextField(
                            value = moveInDate,
                            onValueChange = { moveInDate = it },
                            label = "Move-in Date",
                            modifier = Modifier.weight(1f),
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text("Notice Period", style = MaterialTheme.typography.labelLarge)
                            Box {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 56.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .border(1.dp, StayLynfTheme.semanticColors.cardBorder, RoundedCornerShape(12.dp))
                                        .clickable { showNoticeDropdown = true }
                                        .padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text("$noticeDays days", style = MaterialTheme.typography.bodyLarge)
                                    Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = null)
                                }
                                DropdownMenu(
                                    expanded = showNoticeDropdown,
                                    onDismissRequest = { showNoticeDropdown = false },
                                ) {
                                    listOf(15, 30, 45, 60).forEach { days ->
                                        DropdownMenuItem(
                                            text = { Text("$days days") },
                                            onClick = {
                                                noticeDays = days
                                                showNoticeDropdown = false
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Monthly Rent & Security Deposit
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        StayLynfTextField(
                            value = rentText,
                            onValueChange = { rentText = it.filter(Char::isDigit) },
                            label = "Monthly Rent",
                            prefixText = "₹",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                        )
                        StayLynfTextField(
                            value = depositText,
                            onValueChange = { depositText = it.filter(Char::isDigit) },
                            label = "Security Deposit",
                            prefixText = "₹",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Optional KYC Upload Box (Real Camera + Gallery Picker)
            Text("Tenant KYC Document", style = MaterialTheme.typography.labelLarge)
            val outlineColor = MaterialTheme.colorScheme.outlineVariant
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { kycPhotoCapture.openChooser() },
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    drawRoundRect(
                        color = outlineColor,
                        cornerRadius = CornerRadius(16.dp.toPx(), 16.dp.toPx()),
                        style = Stroke(
                            width = 1.5.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f),
                        ),
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val capturedUri = kycPhotoUri
                    if (capturedUri != null) {
                        CapturedPhotoThumbnail(uri = capturedUri, size = 56.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "KYC Document Attached ✓",
                                style = MaterialTheme.typography.titleMedium,
                                color = StayLynfTheme.semanticColors.paid,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Tap to retake or choose a different photo",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(StayLynfTheme.semanticColors.mintTeal),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CameraAlt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Column {
                            Text(
                                text = "Capture / Upload Aadhaar or ID\n(Stored securely)",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Optional — tap to open Camera or Gallery",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            if (!kycError.isNullOrBlank()) {
                Text(
                    text = kycError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }

    // Figma Frame `1:770` — Tenant Added & 6-Digit Invite Code Bottom Sheet
    val inviteCode = generatedInviteCode
    if (inviteCode != null) {
        val spacedCode = "${inviteCode.take(3)}  ${inviteCode.drop(3)}"
        ModalBottomSheet(
            onDismissRequest = {
                generatedInviteCode = null
                onDoneAfterInvite()
            },
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(StayLynfTheme.semanticColors.paidBg),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        tint = StayLynfTheme.semanticColors.paid,
                        modifier = Modifier.size(30.dp),
                    )
                }

                Text("Tenant Added!", style = MaterialTheme.typography.headlineMedium)

                Text(
                    text = "Share this code with ${fullName.trim().substringBefore(" ")} so they can join StayLynf Resident and view bills & receipts.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, StayLynfTheme.semanticColors.cardBorder),
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "Invite Code • SL-$inviteCode",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = spacedCode,
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 2.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }

                // WhatsApp Share CTA (Green matching Figma 1:770)
                Button(
                    onClick = {
                        val msg = "Welcome to StayLynf! Download StayLynf Resident and enter invite code $inviteCode to join $roomNumber ($bedLabel) and view your rent & electricity bills."
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, msg)
                        }
                        context.startActivity(Intent.createChooser(intent, "Share PG Invite"))
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StayLynfTheme.semanticColors.paid,
                        contentColor = Color.White,
                    ),
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Share Invite on WhatsApp", style = MaterialTheme.typography.labelLarge)
                }

                StayLynfOutlinedButton(
                    text = if (copiedFeedback) "Code Copied ✓" else "Copy Code",
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("StayLynf Invite Code", inviteCode))
                        copiedFeedback = true
                    },
                    leadingIcon = Icons.Outlined.ContentCopy,
                    modifier = Modifier.fillMaxWidth(),
                )

                // BUG-26: Explicit Done button on Invite Code Sheet
                StayLynfPrimaryButton(
                    text = "Done",
                    onClick = {
                        generatedInviteCode = null
                        onDoneAfterInvite()
                    },
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

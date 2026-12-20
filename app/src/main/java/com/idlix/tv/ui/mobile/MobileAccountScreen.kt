package com.idlix.tv.ui.mobile

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.idlix.tv.BuildConfig
import com.idlix.tv.R
import com.idlix.tv.data.api.ApiClient
import com.idlix.tv.data.api.IdlixSource
import com.idlix.tv.data.repository.SubdlRepository
import com.idlix.tv.data.repository.SubdlTestResult
import com.idlix.tv.ui.screens.account.AccountViewModel
import com.idlix.tv.ui.screens.history.ContinueWatchingViewModel
import com.idlix.tv.ui.theme.CinemaBg
import com.idlix.tv.ui.theme.CinemaBorder
import com.idlix.tv.ui.theme.CinemaCrimson
import com.idlix.tv.ui.theme.CinemaSuccess
import com.idlix.tv.ui.theme.CinemaSurface
import com.idlix.tv.ui.theme.CinemaSurfaceElevated
import com.idlix.tv.ui.theme.CinemaTextMuted
import com.idlix.tv.ui.theme.CinemaTextPrimary
import com.idlix.tv.ui.theme.CinemaTextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request

private const val CINEPIXEL_REPO_URL = "https://github.com/afirmansyah26-code/cinepixel"

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MobileAccountScreen(
    onNavigateToPlayer: (contentType: String, contentId: String, title: String, poster: String?, backdrop: String?, slug: String?, season: Int?, episode: Int?) -> Unit,
    modifier: Modifier = Modifier,
    accountViewModel: AccountViewModel = viewModel(),
    historyViewModel: ContinueWatchingViewModel = viewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val keyboardController = LocalSoftwareKeyboardController.current

    val accountState by accountViewModel.uiState.collectAsState()
    val historyState by historyViewModel.uiState.collectAsState()

    var identifier by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    // DoH DNS State
    var selectedDns by remember { mutableStateOf(ApiClient.getDnsProvider()) }

    // Mirror URL State
    var currentMirror by remember { mutableStateOf(ApiClient.getBaseUrl()) }
    var inputMirror by remember { mutableStateOf(currentMirror) }
    var mirrorTestStatus by remember { mutableStateOf<String?>(null) }
    var isMirrorTestSuccess by remember { mutableStateOf(false) }
    var isTestingMirror by remember { mutableStateOf(false) }

    // SubDL Key State
    var currentUseDefaultSubdl by remember { mutableStateOf(SubdlRepository.isUsingDefaultApiKey()) }
    var useDefaultSubdl by remember { mutableStateOf(currentUseDefaultSubdl) }
    var inputSubdlKey by remember { mutableStateOf(SubdlRepository.getCustomApiKey()) }
    var isSubdlKeyVisible by remember { mutableStateOf(false) }
    var subdlTestStatus by remember { mutableStateOf<String?>(null) }
    var isSubdlTestSuccess by remember { mutableStateOf(false) }
    var isTestingSubdl by remember { mutableStateOf(false) }

    var showPositionEditor by remember { mutableStateOf(false) }

    var settingsSavedMsg by remember { mutableStateOf<String?>(null) }

    fun testMirror(rawUrl: String) {
        scope.launch {
            isTestingMirror = true
            mirrorTestStatus = context.getString(R.string.backend_testing)
            val normalized = rawUrl.trim().let {
                val withScheme = if (it.startsWith("http://") || it.startsWith("https://")) it else "https://$it"
                if (withScheme.endsWith("/")) withScheme else "$withScheme/"
            }
            val result = withContext(Dispatchers.IO) {
                val start = System.currentTimeMillis()
                try {
                    val req = Request.Builder().url("${normalized}api/movies?page=1&limit=1").get().build()
                    ApiClient.okHttpClient.newCall(req).execute().use { resp ->
                        val ms = System.currentTimeMillis() - start
                        if (resp.isSuccessful) {
                            true to context.getString(R.string.backend_connected, resp.code, ms)
                        } else {
                            false to context.getString(R.string.backend_failed_http, resp.code)
                        }
                    }
                } catch (e: Exception) {
                    false to context.getString(R.string.backend_failed_error, e.localizedMessage ?: "Timeout")
                }
            }
            isTestingMirror = false
            isMirrorTestSuccess = result.first
            mirrorTestStatus = result.second
        }
    }

    fun testSubdl() {
        if (!useDefaultSubdl && inputSubdlKey.trim().isBlank()) {
            isSubdlTestSuccess = false
            subdlTestStatus = context.getString(R.string.subdl_key_empty_error)
            settingsSavedMsg = null
            return
        }
        scope.launch {
            isTestingSubdl = true
            subdlTestStatus = context.getString(R.string.subdl_testing)
            settingsSavedMsg = null

            val result = SubdlRepository.testSubdlConnection(
                useDefault = useDefaultSubdl,
                customKey = inputSubdlKey
            )

            val mapped = when (result) {
                is SubdlTestResult.Success ->
                    true to context.getString(R.string.subdl_valid)
                is SubdlTestResult.QuotaOrInvalidResponse ->
                    false to context.getString(R.string.subdl_quota_error)
                is SubdlTestResult.HttpError ->
                    false to context.getString(R.string.subdl_invalid_http, result.code)
                is SubdlTestResult.EmptyKey ->
                    false to context.getString(R.string.subdl_key_empty_error)
                is SubdlTestResult.NetworkError ->
                    false to context.getString(R.string.subdl_failed_error, result.message ?: "")
            }

            isTestingSubdl = false
            isSubdlTestSuccess = mapped.first
            subdlTestStatus = mapped.second
        }
    }

    // Device Limit Dialog
    accountState.deviceLimitPrompt?.let { prompt ->
        AlertDialog(
            onDismissRequest = { accountViewModel.dismissDeviceLimitPrompt() },
            containerColor = CinemaSurface,
            titleContentColor = CinemaTextPrimary,
            textContentColor = CinemaTextSecondary,
            title = {
                Text(
                    text = stringResource(R.string.device_limit_title),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.device_limit_desc, prompt.currentCount, prompt.limit)
                )
            },
            confirmButton = {
                Button(
                    onClick = { accountViewModel.confirmReplaceExistingSessions() },
                    colors = ButtonDefaults.buttonColors(containerColor = CinemaCrimson)
                ) {
                    Text(text = stringResource(R.string.replace_and_sign_in), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { accountViewModel.dismissDeviceLimitPrompt() }) {
                    Text(text = stringResource(R.string.cancel), color = CinemaTextSecondary)
                }
            }
        )
    }

    Box(modifier = modifier.fillMaxSize()) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(CinemaBg)
            .statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = stringResource(R.string.account),
                color = CinemaTextPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Black
            )
        }

        // 1. IDLIX Account Section
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(CinemaSurface)
                    .border(1.dp, CinemaBorder, RoundedCornerShape(14.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(CinemaCrimson.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = null,
                                tint = CinemaCrimson,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.account_idlix_title),
                                color = CinemaTextPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (accountState.user != null) {
                                    stringResource(R.string.signed_in_badge)
                                } else {
                                    stringResource(R.string.not_signed_in_badge)
                                },
                                color = if (accountState.user != null) CinemaSuccess else CinemaTextMuted,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    if (accountState.isLoading) {
                        CircularProgressIndicator(
                            color = CinemaCrimson,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                val activeUser = accountState.user
                if (activeUser != null) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(CinemaBg)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = activeUser.effectiveName,
                            color = CinemaTextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        if (activeUser.email.isNotBlank()) {
                            Text(
                                text = activeUser.email,
                                color = CinemaTextSecondary,
                                fontSize = 12.sp
                            )
                        }
                        val tierLabel = activeUser.tier?.takeIf { it.isNotBlank() }
                            ?: if (activeUser.isPremium == true) "Premium" else "Free"
                        MobileSectionBadge(label = tierLabel.uppercase(), accent = activeUser.isPremium == true)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { accountViewModel.refreshSession() },
                            enabled = !accountState.isLoading,
                            border = BorderStroke(1.dp, CinemaBorder),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = CinemaTextPrimary),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.refresh_session), fontSize = 12.sp)
                        }

                        Button(
                            onClick = { accountViewModel.logout() },
                            enabled = !accountState.isLoading,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CinemaCrimson,
                                contentColor = CinemaTextPrimary
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.sign_out), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    Text(
                        text = stringResource(R.string.account_idlix_subtitle),
                        color = CinemaTextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )

                    OutlinedTextField(
                        value = identifier,
                        onValueChange = {
                            identifier = it
                            accountViewModel.clearMessages()
                        },
                        label = { Text(stringResource(R.string.email_or_username), fontSize = 13.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        colors = mobileFieldColors(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Next
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = password,
                        onValueChange = {
                            password = it
                            accountViewModel.clearMessages()
                        },
                        label = { Text(stringResource(R.string.password), fontSize = 13.sp) },
                        singleLine = true,
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = null,
                                    tint = CinemaTextSecondary
                                )
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = mobileFieldColors(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = {
                            keyboardController?.hide()
                            accountViewModel.login(identifier, password)
                        }),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = {
                            keyboardController?.hide()
                            accountViewModel.login(identifier, password)
                        },
                        enabled = !accountState.isLoading,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CinemaCrimson,
                            contentColor = CinemaTextPrimary
                        ),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(vertical = 13.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.sign_in),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                accountState.error?.let { err ->
                    StatusBanner(isSuccess = false, text = err)
                }
                accountState.statusMessage?.let { msg ->
                    StatusBanner(isSuccess = true, text = msg)
                }
            }
        }

        // 2. Continue Watching / History
        if (historyState.items.isNotEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(CinemaSurface)
                        .border(1.dp, CinemaBorder, RoundedCornerShape(14.dp))
                        .padding(vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.History, contentDescription = null, tint = CinemaCrimson, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.continue_watching),
                                color = CinemaTextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        TextButton(onClick = { historyViewModel.clearAll() }) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = null, tint = CinemaTextSecondary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.clear_all), color = CinemaTextSecondary, fontSize = 12.sp)
                        }
                    }

                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(historyState.items, key = { it.contentId }) { item ->
                            MobileContinueWatchingCard(
                                item = item,
                                onClick = {
                                    onNavigateToPlayer(
                                        item.contentType,
                                        item.contentId,
                                        item.title,
                                        item.posterUrl,
                                        item.backdropUrl,
                                        item.slug,
                                        item.seasonNumber,
                                        item.episodeNumber
                                    )
                                },
                                onRemove = { historyViewModel.removeItem(item.contentId) }
                            )
                        }
                    }
                }
            }
        }

        // 3. DNS-over-HTTPS (DoH) Selector
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(CinemaSurface)
                    .border(1.dp, CinemaBorder, RoundedCornerShape(14.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Dns, contentDescription = null, tint = CinemaCrimson, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.dns_header),
                        color = CinemaTextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Text(
                    text = stringResource(R.string.dns_desc),
                    color = CinemaTextSecondary,
                    fontSize = 12.sp
                )

                val dnsOptions = listOf(
                    ApiClient.DNS_CLOUDFLARE to stringResource(R.string.dns_cloudflare),
                    ApiClient.DNS_ADGUARD to stringResource(R.string.dns_adguard),
                    ApiClient.DNS_GOOGLE to stringResource(R.string.dns_google),
                    ApiClient.DNS_SYSTEM to stringResource(R.string.dns_system)
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    dnsOptions.forEach { (id, label) ->
                        val isSelected = selectedDns == id
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                selectedDns = id
                                ApiClient.setDnsProvider(id)
                                settingsSavedMsg = context.getString(R.string.settings_saved_success)
                            },
                            label = {
                                Text(
                                    text = label,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = CinemaBg,
                                labelColor = CinemaTextSecondary,
                                selectedContainerColor = CinemaCrimson,
                                selectedLabelColor = CinemaTextPrimary
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = isSelected,
                                borderColor = CinemaBorder,
                                selectedBorderColor = CinemaCrimson
                            )
                        )
                    }
                }
            }
        }

        // 4. Mirror Domain & SubDL Settings
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(CinemaSurface)
                    .border(1.dp, CinemaBorder, RoundedCornerShape(14.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Language, contentDescription = null, tint = CinemaCrimson, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.backend_api_header),
                        color = CinemaTextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Text(
                    text = stringResource(R.string.mirror_domain_desc),
                    color = CinemaTextSecondary,
                    fontSize = 12.sp
                )

                Text(
                    text = stringResource(R.string.active_backend_url, currentMirror),
                    color = CinemaTextMuted,
                    fontSize = 11.sp
                )

                OutlinedTextField(
                    value = inputMirror,
                    onValueChange = {
                        inputMirror = it
                        mirrorTestStatus = null
                        settingsSavedMsg = null
                    },
                    placeholder = { Text(IdlixSource.DEFAULT_BASE_URL, color = CinemaTextMuted, fontSize = 13.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = mobileFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { testMirror(inputMirror) },
                        enabled = !isTestingMirror,
                        border = BorderStroke(1.dp, CinemaBorder),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CinemaTextPrimary),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = if (isTestingMirror) stringResource(R.string.testing) else stringResource(R.string.test_backend_connection),
                            fontSize = 12.sp
                        )
                    }

                    TextButton(
                        onClick = {
                            inputMirror = IdlixSource.DEFAULT_BASE_URL
                            mirrorTestStatus = null
                        }
                    ) {
                        Text(
                            text = stringResource(R.string.reset_default_url),
                            color = CinemaTextSecondary,
                            fontSize = 12.sp
                        )
                    }
                }

                mirrorTestStatus?.let { StatusBanner(isSuccess = isMirrorTestSuccess, text = it) }

                Spacer(modifier = Modifier.height(6.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Subtitles, contentDescription = null, tint = CinemaCrimson, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.subdl_api_header),
                        color = CinemaTextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Text(
                    text = if (currentUseDefaultSubdl) {
                        stringResource(R.string.subdl_active_default)
                    } else {
                        stringResource(R.string.subdl_active_custom)
                    },
                    color = if (currentUseDefaultSubdl) CinemaSuccess else CinemaTextMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )

                Text(
                    text = stringResource(R.string.subdl_api_desc),
                    color = CinemaTextSecondary,
                    fontSize = 12.sp
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OptionPillButton(
                        text = stringResource(R.string.subdl_mode_default),
                        isSelected = useDefaultSubdl,
                        onClick = {
                            useDefaultSubdl = true
                            subdlTestStatus = null
                            settingsSavedMsg = null
                        },
                        modifier = Modifier.weight(1f)
                    )
                    OptionPillButton(
                        text = stringResource(R.string.subdl_mode_custom),
                        isSelected = !useDefaultSubdl,
                        onClick = {
                            useDefaultSubdl = false
                            subdlTestStatus = null
                            settingsSavedMsg = null
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                if (useDefaultSubdl) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CinemaBg, RoundedCornerShape(10.dp))
                            .border(1.dp, CinemaBorder, RoundedCornerShape(10.dp))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Key, contentDescription = null, tint = CinemaSuccess, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.subdl_default_hidden_info),
                            color = CinemaTextSecondary,
                            fontSize = 12.sp
                        )
                    }

                    OutlinedButton(
                        onClick = { testSubdl() },
                        enabled = !isTestingSubdl,
                        border = BorderStroke(1.dp, CinemaBorder),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CinemaTextPrimary),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = if (isTestingSubdl) stringResource(R.string.testing) else stringResource(R.string.subdl_test_connection),
                            fontSize = 12.sp
                        )
                    }
                } else {
                    OutlinedTextField(
                        value = inputSubdlKey,
                        onValueChange = {
                            inputSubdlKey = it
                            subdlTestStatus = null
                            settingsSavedMsg = null
                        },
                        leadingIcon = { Icon(Icons.Default.Key, contentDescription = null, tint = CinemaTextMuted, modifier = Modifier.size(18.dp)) },
                        trailingIcon = {
                            IconButton(onClick = { isSubdlKeyVisible = !isSubdlKeyVisible }) {
                                Icon(
                                    imageVector = if (isSubdlKeyVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (isSubdlKeyVisible) stringResource(R.string.hide_api_key) else stringResource(R.string.show_api_key),
                                    tint = CinemaTextMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        },
                        placeholder = { Text("subdl__your_api_key_here", color = CinemaTextMuted, fontSize = 13.sp) },
                        visualTransformation = if (isSubdlKeyVisible) VisualTransformation.None else PasswordVisualTransformation('*'),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        colors = mobileFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedButton(
                        onClick = { testSubdl() },
                        enabled = !isTestingSubdl,
                        border = BorderStroke(1.dp, CinemaBorder),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CinemaTextPrimary),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = if (isTestingSubdl) stringResource(R.string.testing) else stringResource(R.string.test_subdl_key),
                            fontSize = 12.sp
                        )
                    }
                }

                subdlTestStatus?.let { StatusBanner(isSuccess = isSubdlTestSuccess, text = it) }

                Button(
                    onClick = {
                        keyboardController?.hide()
                        if (!useDefaultSubdl && inputSubdlKey.trim().isBlank()) {
                            isSubdlTestSuccess = false
                            subdlTestStatus = context.getString(R.string.subdl_key_empty_error)
                            settingsSavedMsg = null
                            return@Button
                        }
                        ApiClient.setBaseUrl(inputMirror)
                        currentMirror = ApiClient.getBaseUrl()
                        inputMirror = currentMirror
                        SubdlRepository.setSubdlConfig(
                            useDefault = useDefaultSubdl,
                            customKey = inputSubdlKey
                        )
                        currentUseDefaultSubdl = SubdlRepository.isUsingDefaultApiKey()
                        useDefaultSubdl = currentUseDefaultSubdl
                        inputSubdlKey = SubdlRepository.getCustomApiKey()
                        settingsSavedMsg = context.getString(R.string.settings_saved_success)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CinemaCrimson,
                        contentColor = CinemaTextPrimary
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.save_all_settings),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                settingsSavedMsg?.let { StatusBanner(isSuccess = true, text = it) }
            }
        }

        // 4b. Player & Subtitle Appearance
        item {
            MobilePlayerAppearanceCard(
                onOpenPositionEditor = { showPositionEditor = true }
            )
        }

        // 5. About Footer
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(CinemaSurface)
                    .border(1.dp, CinemaBorder, RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Info, contentDescription = null, tint = CinemaTextSecondary, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "${stringResource(R.string.app_name)} ${stringResource(R.string.version_format, BuildConfig.VERSION_NAME)}",
                            color = CinemaTextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(R.string.about_subtitle),
                            color = CinemaTextMuted,
                            fontSize = 11.sp
                        )
                    }
                }

                TextButton(
                    onClick = {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(CINEPIXEL_REPO_URL))
                        if (runCatching { context.startActivity(intent) }.isFailure) {
                            Toast.makeText(context, CINEPIXEL_REPO_URL, Toast.LENGTH_LONG).show()
                        }
                    }
                ) {
                    Text(
                        text = "GitHub",
                        color = CinemaCrimson,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }

    if (showPositionEditor) {
        MobileSubtitlePositionEditorScreen(
            onBack = { showPositionEditor = false },
            modifier = Modifier.fillMaxSize()
        )
    }
    }
}

@Composable
private fun mobileFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = CinemaBg,
    unfocusedContainerColor = CinemaBg,
    focusedBorderColor = CinemaCrimson,
    unfocusedBorderColor = CinemaBorder,
    focusedTextColor = CinemaTextPrimary,
    unfocusedTextColor = CinemaTextPrimary,
    focusedLabelColor = CinemaCrimson,
    unfocusedLabelColor = CinemaTextSecondary,
    cursorColor = CinemaCrimson
)

@Composable
private fun StatusBanner(isSuccess: Boolean, text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (isSuccess) CinemaSuccess.copy(alpha = 0.14f) else CinemaCrimson.copy(alpha = 0.15f))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Icon(
            imageVector = if (isSuccess) Icons.Default.CheckCircle else Icons.Default.Error,
            contentDescription = null,
            tint = if (isSuccess) CinemaSuccess else CinemaCrimson,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = text,
            color = if (isSuccess) CinemaSuccess else CinemaCrimson,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

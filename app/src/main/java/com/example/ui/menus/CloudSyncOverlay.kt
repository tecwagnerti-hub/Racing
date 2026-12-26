package com.example.ui.menus

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.combatroad.firebase.CloudSyncRepository
import com.example.combatroad.firebase.CloudSyncViewModel
import com.example.combatroad.firebase.CloudTrackRecord
import com.example.combatroad.firebase.CloudUiState
import com.example.combatroad.firebase.firebaseUnavailableReason
import com.example.combatroad.firebase.getAppSigningSha1
import com.example.combatroad.firebase.onGoogleSignInClicked
import com.example.combatroad.firebase.safeFirebaseAuth
import com.example.combatroad.firebase.signOutGoogle
import com.example.combatroad.game.Catalog
import com.example.combatroad.model.CareerRecords
import com.example.ui.hud.formatRaceTime
import com.example.ui.theme.CombatColors
import com.example.ui.theme.InterFamily
import com.example.ui.theme.OrbitronFamily
import com.example.ui.theme.RajdhaniFamily
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

@Composable
fun CloudSyncOverlay(
    localCareer: CareerRecords,
    onApplyMergedCareer: (CareerRecords) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val unavailableReason = remember(context) { firebaseUnavailableReason(context) }
    val firebaseAvailable = unavailableReason == null
    val firebaseAuth = remember(context) { safeFirebaseAuth(context) }
    var currentUser by remember { mutableStateOf(firebaseAuth?.currentUser) }
    DisposableEffect(firebaseAuth) {
        if (firebaseAuth == null) {
            onDispose { }
        } else {
            val listener = FirebaseAuth.AuthStateListener { auth ->
                currentUser = auth.currentUser
            }
            firebaseAuth.addAuthStateListener(listener)
            onDispose { firebaseAuth.removeAuthStateListener(listener) }
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xF2040710),
                        Color(0xF6070B16),
                        Color(0xF804060D)
                    )
                )
            )
            .safeDrawingPadding()
            .padding(
                horizontal = 12.dp,
                vertical = 8.dp
            )
            .testTag("cloud_sync_overlay")
    ) {
        val isShortHeight = maxHeight < 460.dp
        val isNarrow = maxWidth < 460.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 980.dp)
                .align(Alignment.Center)
                .background(
                    Brush.linearGradient(listOf(Color(0xF00B111E), Color(0xF4080C15))),
                    RoundedCornerShape(20.dp)
                )
                .border(
                    width = 1.2.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            CombatColors.CyanNeon.copy(alpha = 0.55f),
                            Color.White.copy(alpha = 0.14f),
                            CombatColors.EmeraldGo.copy(alpha = 0.45f)
                        )
                    ),
                    shape = RoundedCornerShape(20.dp)
                )
                .padding(horizontal = if (isNarrow) 12.dp else 14.dp, vertical = if (isShortHeight) 10.dp else 14.dp),
            verticalArrangement = Arrangement.spacedBy(if (isShortHeight) 8.dp else 12.dp)
        ) {
            // Responsive Header (prevents title from crushing the OFFLINE/CONECTADO badge)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .background(Color(0xFF131B29), RoundedCornerShape(12.dp))
                            .border(1.dp, CombatColors.CyanNeon.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                            .testTag("cloud_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Voltar ao menu",
                            tint = CombatColors.CyanNeon
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isNarrow) "FIREBASE · CONTA GOOGLE" else "FIREBASE · NUVEM & CONTA GOOGLE",
                            color = CombatColors.CyanNeon,
                            fontFamily = OrbitronFamily,
                            fontSize = if (isNarrow) 7.5.sp else 8.5.sp,
                            letterSpacing = 0.6.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isNarrow) "NUVEM" else "SALVAMENTO NA NUVEM",
                            color = Color.White,
                            fontFamily = RajdhaniFamily,
                            fontWeight = FontWeight.Bold,
                            fontStyle = FontStyle.Italic,
                            fontSize = when {
                                isNarrow -> 20.sp
                                isShortHeight -> 19.sp
                                else -> 22.sp
                            },
                            letterSpacing = 1.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                val signedIn = currentUser != null
                Row(
                    modifier = Modifier
                        .wrapContentWidth(unbounded = true)
                        .background(
                            if (signedIn) CombatColors.EmeraldGo.copy(alpha = 0.18f) else CombatColors.SlateMuted.copy(alpha = 0.16f),
                            RoundedCornerShape(10.dp)
                        )
                        .border(
                            1.dp,
                            if (signedIn) CombatColors.EmeraldGo.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.15f),
                            RoundedCornerShape(10.dp)
                        )
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = if (signedIn) Icons.Filled.CloudDone else Icons.Filled.CloudOff,
                        contentDescription = if (signedIn) "Conectado" else "Offline",
                        tint = if (signedIn) CombatColors.EmeraldGo else CombatColors.SlateMuted,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (signedIn) "ONLINE" else "OFFLINE",
                        color = if (signedIn) CombatColors.EmeraldGo else CombatColors.SlateText,
                        fontFamily = OrbitronFamily,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            // Strictly gate all Firestore listeners & ViewModels behind Google Sign-In
            val user = currentUser
            if (user == null) {
                CloudAuthGate(
                    firebaseAvailable = firebaseAvailable,
                    unavailableReason = unavailableReason,
                    onAuthSuccess = { currentUser = firebaseAuth?.currentUser },
                    modifier = Modifier.weight(1f)
                )
            } else {
                val uid = user.uid
                val displayName = user.displayName?.takeIf { it.isNotBlank() }
                    ?: user.email?.substringBefore("@")
                    ?: "Piloto"
                val email = user.email.orEmpty()
                key(uid) {
                    CloudSyncDashboard(
                        currentUserId = uid,
                        displayName = displayName,
                        email = email,
                        localCareer = localCareer,
                        onApplyMergedCareer = onApplyMergedCareer,
                        onSignedOut = { currentUser = null },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun CloudAuthGate(
    firebaseAvailable: Boolean,
    unavailableReason: String?,
    onAuthSuccess: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val appSha1 = remember(context) { getAppSigningSha1(context) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val startSignIn = {
        isLoading = true
        errorMessage = null
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                isLoading = false
                onAuthSuccess()
            },
            onAuthError = { msg ->
                isLoading = false
                errorMessage = msg
            },
            scope = scope,
            onAuthCancelled = { reason ->
                isLoading = false
                if (!reason.isNullOrBlank()) {
                    errorMessage = reason
                }
            }
        )
    }

    val signInButton: @Composable (Modifier) -> Unit = { btnMod ->
        Button(
            onClick = startSignIn,
            enabled = firebaseAvailable && !isLoading,
            colors = ButtonDefaults.buttonColors(
                containerColor = CombatColors.CyanNeon,
                contentColor = CombatColors.DeepSpace,
                disabledContainerColor = Color(0xFF263140),
                disabledContentColor = CombatColors.SlateMuted
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = btnMod
                .requiredHeightIn(min = 48.dp)
                .widthIn(min = 220.dp)
                .testTag("google_sign_in_button")
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = CombatColors.DeepSpace,
                    strokeWidth = 2.dp
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "CONECTANDO...",
                    fontFamily = RajdhaniFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    maxLines = 1
                )
            } else {
                Icon(Icons.Filled.Person, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Sign in with Google",
                    fontFamily = RajdhaniFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    maxLines = 1
                )
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xAA0D1320), RoundedCornerShape(16.dp))
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(16.dp))
    ) {
        val isShortLandscape = maxWidth > maxHeight && maxHeight < 420.dp

        if (isShortLandscape) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .background(CombatColors.CyanNeon.copy(alpha = 0.16f), CircleShape)
                            .border(1.5.dp, CombatColors.CyanNeon.copy(alpha = 0.6f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Cloud,
                            contentDescription = null,
                            tint = CombatColors.CyanNeon,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Text(
                        text = "ENTRE COM SUA CONTA GOOGLE",
                        color = Color.White,
                        fontFamily = RajdhaniFamily,
                        fontWeight = FontWeight.Bold,
                        fontStyle = FontStyle.Italic,
                        fontSize = 18.sp,
                        letterSpacing = 0.8.sp,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Salve seus pontos de carreira, carros desbloqueados, medalhas e recordes na nuvem.",
                        color = CombatColors.SlateMuted,
                        fontFamily = InterFamily,
                        fontSize = 11.5.sp,
                        textAlign = TextAlign.Center
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    unavailableReason?.let { reason ->
                        Text(
                            text = reason,
                            color = CombatColors.AmberLight,
                            fontFamily = InterFamily,
                            fontSize = 10.5.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(CombatColors.AmberGold.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                                .border(1.dp, CombatColors.AmberGold.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                    errorMessage?.let { msg ->
                        SelectionContainer {
                            Text(
                                text = msg,
                                color = CombatColors.RoseAlert,
                                fontFamily = InterFamily,
                                fontSize = 10.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(CombatColors.RoseAlert.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                                    .border(1.dp, CombatColors.RoseAlert.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                    signInButton(Modifier.fillMaxWidth().height(48.dp))
                    appSha1?.let { sha ->
                        Text(
                            text = "SHA-1: $sha",
                            color = CombatColors.SlateMuted.copy(alpha = 0.65f),
                            fontFamily = InterFamily,
                            fontSize = 8.5.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .background(CombatColors.CyanNeon.copy(alpha = 0.16f), CircleShape)
                        .border(1.5.dp, CombatColors.CyanNeon.copy(alpha = 0.6f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Cloud,
                        contentDescription = null,
                        tint = CombatColors.CyanNeon,
                        modifier = Modifier.size(34.dp)
                    )
                }

                Spacer(Modifier.height(14.dp))

                Text(
                    text = "ENTRE COM SUA CONTA GOOGLE",
                    color = Color.White,
                    fontFamily = RajdhaniFamily,
                    fontWeight = FontWeight.Bold,
                    fontStyle = FontStyle.Italic,
                    fontSize = 20.sp,
                    letterSpacing = 0.9.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Salve seus pontos de carreira, carros desbloqueados, medalhas e melhores voltas na nuvem com segurança.",
                    color = CombatColors.SlateMuted,
                    fontFamily = InterFamily,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 460.dp)
                )

                unavailableReason?.let { reason ->
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = reason,
                        color = CombatColors.AmberLight,
                        fontFamily = InterFamily,
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .widthIn(max = 460.dp)
                            .background(CombatColors.AmberGold.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                            .border(1.dp, CombatColors.AmberGold.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }

                errorMessage?.let { msg ->
                    Spacer(Modifier.height(10.dp))
                    SelectionContainer {
                        Text(
                            text = msg,
                            color = CombatColors.RoseAlert,
                            fontFamily = InterFamily,
                            fontSize = 10.5.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .widthIn(max = 460.dp)
                                .background(CombatColors.RoseAlert.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                                .border(1.dp, CombatColors.RoseAlert.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                Spacer(Modifier.height(18.dp))

                signInButton(Modifier.height(48.dp))

                appSha1?.let { sha ->
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "SHA-1 do APK: $sha",
                        color = CombatColors.SlateMuted.copy(alpha = 0.65f),
                        fontFamily = InterFamily,
                        fontSize = 9.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun CloudSyncDashboard(
    currentUserId: String,
    displayName: String,
    email: String,
    localCareer: CareerRecords,
    onApplyMergedCareer: (CareerRecords) -> Unit,
    onSignedOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val cloudVm: CloudSyncViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = if (databaseId.isBlank()) {
                    FirebaseFirestore.getInstance()
                } else {
                    FirebaseFirestore.getInstance(databaseId)
                }
                CloudSyncViewModel(CloudSyncRepository(db), currentUserId)
            }
        }
    )

    val profileState by cloudVm.profileState.collectAsStateWithLifecycle()
    val recordsState by cloudVm.trackRecordsState.collectAsStateWithLifecycle()
    val isSyncing by cloudVm.isSyncing.collectAsStateWithLifecycle()
    val statusMsg by cloudVm.statusMessage.collectAsStateWithLifecycle()
    val isError by cloudVm.isError.collectAsStateWithLifecycle()

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val isCompact = maxWidth < 640.dp || maxHeight > maxWidth
        val isShortDashboard = maxHeight < 360.dp

        val accountCard: @Composable (Modifier) -> Unit = { cardMod ->
            Column(
                modifier = cardMod
                    .background(Color(0xCC0D1320), RoundedCornerShape(14.dp))
                    .border(1.dp, CombatColors.CyanNeon.copy(alpha = 0.28f), RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .background(CombatColors.CyanNeon.copy(alpha = 0.2f), CircleShape)
                            .border(1.dp, CombatColors.CyanNeon, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Person, contentDescription = null, tint = CombatColors.CyanNeon)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = displayName,
                            color = Color.White,
                            fontFamily = RajdhaniFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (email.isNotBlank()) {
                            Text(
                                text = email,
                                color = CombatColors.SlateMuted,
                                fontFamily = InterFamily,
                                fontSize = 10.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                when (val pState = profileState) {
                    is CloudUiState.Loading -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = CombatColors.CyanNeon)
                            Text("Carregando backup na nuvem...", color = CombatColors.SlateMuted, fontSize = 11.sp)
                        }
                    }
                    is CloudUiState.Error -> {
                        Text(
                            text = pState.message,
                            color = CombatColors.RoseAlert,
                            fontSize = 10.5.sp
                        )
                    }
                    is CloudUiState.Success -> {
                        val cloud = pState.data
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CloudStatChip("PONTOS", "${cloud?.careerPoints ?: 0}", CombatColors.PurpleCareer, Modifier.weight(1f))
                            CloudStatChip("VITÓRIAS", "${cloud?.totalWins ?: 0}", CombatColors.AmberGold, Modifier.weight(1f))
                            CloudStatChip("CARROS", "${cloud?.unlockedCarIds?.size ?: 0}", CombatColors.EmeraldGo, Modifier.weight(1f))
                        }
                        Text(
                            text = if (cloud == null) {
                                "Nenhum backup encontrado ainda. Toque em Sincronizar para salvar seu progresso."
                            } else {
                                "Local: ${localCareer.careerPoints} pts · ${localCareer.bestLapsByTrack.size} voltas salvas"
                            },
                            color = CombatColors.SlateMuted,
                            fontFamily = InterFamily,
                            fontSize = 10.5.sp
                        )
                    }
                }

                statusMsg?.let { msg ->
                    Text(
                        text = msg,
                        color = if (isError) CombatColors.RoseAlert else CombatColors.EmeraldGo,
                        fontFamily = InterFamily,
                        fontSize = 11.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                if (isError) CombatColors.RoseAlert.copy(alpha = 0.14f)
                                else CombatColors.EmeraldGo.copy(alpha = 0.14f),
                                RoundedCornerShape(8.dp)
                            )
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }

                if (!isCompact && !isShortDashboard) {
                    Spacer(Modifier.weight(1f))
                }

                Button(
                    onClick = {
                        cloudVm.syncCareer(
                            displayName = displayName,
                            localCareer = localCareer,
                            onMergedCareer = onApplyMergedCareer
                        )
                    },
                    enabled = !isSyncing,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CombatColors.AmberGold,
                        contentColor = CombatColors.DeepSpace
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("cloud_sync_now_button")
                ) {
                    if (isSyncing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = CombatColors.DeepSpace,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isSyncing) "SINCRONIZANDO..." else "SINCRONIZAR AGORA",
                        fontFamily = RajdhaniFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        maxLines = 1
                    )
                }

                OutlinedButton(
                    onClick = {
                        signOutGoogle(
                            credentialManager = credentialManager,
                            scope = scope,
                            onSignOutComplete = onSignedOut,
                            context = context
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CombatColors.SlateText),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("cloud_sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "SAIR DA CONTA GOOGLE",
                        fontFamily = RajdhaniFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        maxLines = 1
                    )
                }
            }
        }

        val recordsCard: @Composable (Modifier) -> Unit = { recMod ->
            Column(
                modifier = recMod
                    .background(Color(0xCC0D1320), RoundedCornerShape(14.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Filled.CloudSync, contentDescription = null, tint = CombatColors.AmberLight, modifier = Modifier.size(18.dp))
                    Text(
                        text = "RECORDES NA NUVEM",
                        color = CombatColors.AmberLight,
                        fontFamily = OrbitronFamily,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                }

                when (val rState = recordsState) {
                    is CloudUiState.Loading -> {
                        Box(
                            modifier = if (isCompact) Modifier.fillMaxWidth().height(120.dp) else Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = CombatColors.CyanNeon)
                        }
                    }
                    is CloudUiState.Error -> {
                        Box(
                            modifier = if (isCompact) Modifier.fillMaxWidth().height(100.dp) else Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(rState.message, color = CombatColors.RoseAlert, fontSize = 11.5.sp)
                        }
                    }
                    is CloudUiState.Success -> {
                        val items = rState.data
                        if (items.isEmpty()) {
                            Column(
                                modifier = if (isCompact) Modifier.fillMaxWidth().padding(vertical = 18.dp) else Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = CombatColors.SlateMuted, modifier = Modifier.size(34.dp))
                                Spacer(Modifier.height(6.dp))
                                Text("Nenhum recorde sincronizado ainda", color = Color.White, fontFamily = RajdhaniFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text("Use Sincronizar Agora para enviar suas melhores voltas.", color = CombatColors.SlateMuted, fontSize = 11.sp)
                            }
                        } else {
                            LazyColumn(
                                modifier = if (isCompact) Modifier.fillMaxWidth().heightIn(max = 260.dp) else Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(items, key = { it.trackId }) { rec ->
                                    CloudTrackRecordRow(
                                        record = rec,
                                        onDelete = { cloudVm.deleteRecord(rec.trackId) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (isCompact) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                accountCard(Modifier.fillMaxWidth())
                recordsCard(Modifier.fillMaxWidth())
            }
        } else {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                accountCard(
                    Modifier
                        .weight(0.95f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                )
                recordsCard(Modifier.weight(1.1f).fillMaxHeight())
            }
        }
    }
}

@Composable
private fun CloudStatChip(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(accent.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, color = accent, fontFamily = OrbitronFamily, fontSize = 7.sp, fontWeight = FontWeight.Bold)
        Text(value, color = Color.White, fontFamily = RajdhaniFamily, fontWeight = FontWeight.Bold, fontSize = 17.sp)
    }
}

@Composable
private fun CloudTrackRecordRow(
    record: CloudTrackRecord,
    onDelete: () -> Unit
) {
    val trackName = remember(record.trackId) {
        Catalog.TRACKS_CATALOG.firstOrNull { it.id == record.trackId }?.name ?: record.trackId
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF131B2A), RoundedCornerShape(10.dp))
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(10.dp))
            .padding(start = 10.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(trackName, color = Color.White, fontFamily = RajdhaniFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                text = "${record.carName} · ${record.stars}★ · ${record.medal.uppercase()}",
                color = CombatColors.SlateMuted,
                fontFamily = InterFamily,
                fontSize = 9.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = formatRaceTime(record.timeSec.toFloat()),
            color = CombatColors.AmberLight,
            fontFamily = OrbitronFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
        IconButton(
            onClick = onDelete,
            modifier = Modifier.size(48.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.DeleteOutline,
                contentDescription = "Remover recorde",
                tint = CombatColors.SlateMuted,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

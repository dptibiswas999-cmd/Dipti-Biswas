package com.example

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.random.Random

// Game events models
data class ZombieEvent(
    val id: String,
    val title: String,
    val description: String,
    val icon: ImageVector,
    val optionAText: String,
    val optionBText: String,
    val optionAImpactDesc: String,
    val optionBImpactDesc: String,
    val optionACostCheck: (ZombieGameState) -> Boolean = { true },
    val optionBCostCheck: (ZombieGameState) -> Boolean = { true },
    val onOptionA: (ZombieGameState) -> ZombieGameState,
    val onOptionB: (ZombieGameState) -> ZombieGameState
)

// Main Game State
data class ZombieGameState(
    val day: Int = 1,
    val population: Int = 100,
    val brains: Double = 60.0,
    val security: Int = 50,     // 0 - 100
    val happiness: Int = 50,    // 0 - 100
    val zombucks: Int = 150,
    // Upgrades
    val hasCloningVats: Boolean = false,
    val hasTurrets: Boolean = false,
    val hasSlimeFountains: Boolean = false,
    val hasMudBaths: Boolean = false,
    // Modifiers from events
    val veggieModeActive: Boolean = false,
    val touristZoneActive: Boolean = false,
    // Historic log
    val logLedger: List<String> = listOf("Your Zombie Metropolis is founded! Feed them brains!"),
    val highScore: Int = 1,
    val currentEvent: ZombieEvent? = null
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    contentWindowInsets = WindowInsets.safeDrawing
                ) { innerPadding ->
                    ZombieManagerGameScreen(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    )
                }
            }
        }
    }
}

// Global list of zany humorous random events
val randomEventPool = listOf(
    ZombieEvent(
        id = "strike",
        title = "Zombie Brain-Freezer Strike!",
        description = "The cold-storage icebox workers have organized! They claim frozen parietal lobes are giving them brain-freeze and demand warmer neck-warmers.",
        icon = Icons.Default.Warning,
        optionAText = "Distribute Soft Scarves",
        optionBText = "Send Goon Squads",
        optionAImpactDesc = "Costs 15 Zombucks, +20 Happiness",
        optionBImpactDesc = "Costs 20% Happiness, +15% Security (Requires 40% Security)",
        optionACostCheck = { it.zombucks >= 15 },
        optionBCostCheck = { it.security >= 40 },
        onOptionA = { state ->
            state.copy(
                zombucks = state.zombucks - 15,
                happiness = (state.happiness + 20).coerceAtMost(100),
                logLedger = listOf("Day ${state.day}: Plushed scarves handed out. Happy cold-walkers!") + state.logLedger
            )
        },
        onOptionB = { state ->
            state.copy(
                happiness = (state.happiness - 20).coerceAtAtLeast(0),
                security = (state.security + 15).coerceAtMost(100),
                logLedger = listOf("Day ${state.day}: Strike broken by heavy hands. Frowns all-round.") + state.logLedger
            )
        }
    ),
    ZombieEvent(
        id = "veggie_strike",
        title = "Green Pea-Brains Protest!",
        description = "A sophisticated pack of modern, eco-friendly zombies has begun picketing, claiming organic cauli-brains are healthier and more sustainable.",
        icon = Icons.Default.Info,
        optionAText = "Go Organic (Veggie-Mode!)",
        optionBText = "Scoff & Double Meat",
        optionAImpactDesc = "Consumes 60% fewer brains, but slows population growth",
        optionBImpactDesc = "+15% Happiness, but brains are consumed much faster",
        onOptionA = { state ->
            state.copy(
                veggieModeActive = true,
                logLedger = listOf("Day ${state.day}: Veggie diets active! Brain consumption reduced.") + state.logLedger
            )
        },
        onOptionB = { state ->
            state.copy(
                veggieModeActive = false,
                happiness = (state.happiness + 15).coerceAtMost(100),
                logLedger = listOf("Day ${state.day}: Double-brains served. Zombies burping happily!") + state.logLedger
            )
        }
    ),
    ZombieEvent(
        id = "tourists",
        title = "Invasive TikTok Daredevils!",
        description = "A group of human teenagers sneaked past the outer fences to film selfie dances on top of sacred tombstone mausoleums!",
        icon = Icons.Default.Notifications,
        optionAText = "Monetize it! (Z-Tourism)",
        optionBText = "Frighten & Snack",
        optionAImpactDesc = "+80 Zombucks, but decays security and minor happiness",
        optionBImpactDesc = "Gain +20.0 Brains, +15% Security, but lose tourist coins",
        onOptionA = { state ->
            state.copy(
                zombucks = state.zombucks + 80,
                security = (state.security - 15).coerceAtLeast(0),
                happiness = (state.happiness - 5).coerceAtLeast(0),
                touristZoneActive = true,
                logLedger = listOf("Day ${state.day}: Monetized silly humans as tourist props. Easy money!") + state.logLedger
            )
        },
        onOptionB = { state ->
            state.copy(
                brains = state.brains + 20.0,
                security = (state.security + 15).coerceAtMost(100),
                logLedger = listOf("Day ${state.day}: Humans chased away. Delicious organic snacks retrieved.") + state.logLedger
            )
        }
    ),
    ZombieEvent(
        id = "toxic_downpour",
        title = "Radioactive Acid Rain!",
        description = "A gorgeous neon-green storm is gathering above Zombisburg. Sparkly atomic acid water is beginning to splash down!",
        icon = Icons.Default.Build,
        optionAText = "Dance Bare-Skull",
        optionBText = "Huddle Under Tombs",
        optionAImpactDesc = "Mutates +25 zombies, +30% Happiness, but melts fences (-15% Security)",
        optionBImpactDesc = "Safe turn, but zombies complain in damp damp crypts",
        onOptionA = { state ->
            state.copy(
                population = state.population + 25,
                happiness = (state.happiness + 30).coerceAtMost(100),
                security = (state.security - 15).coerceAtLeast(0),
                logLedger = listOf("Day ${state.day}: Spooky green party under acid rain! Fences partly melted.") + state.logLedger
            )
        },
        onOptionB = { state ->
            state.copy(
                happiness = (state.happiness - 5).coerceAtLeast(0),
                logLedger = listOf("Day ${state.day}: Huddled safe in damp catacombs. How boring.") + state.logLedger
            )
        }
    ),
    ZombieEvent(
        id = "lawn_flamingo",
        title = "The Deity of Sector-4",
        description = "A scavenger unit brought back a bright pink plastic yard flamingo. A local horde of zombies has grouped around it, worshiping it as a majestic pink god.",
        icon = Icons.Default.Star,
        optionAText = "Erect Golden Shrine",
        optionBText = "Grind It For Scrap",
        optionAImpactDesc = "Costs 40 Zombucks, gives+30 Happiness",
        optionBImpactDesc = "Recycle it for +25 Zombucks, -15% Happiness",
        optionACostCheck = { it.zombucks >= 40 },
        onOptionA = { state ->
            state.copy(
                zombucks = state.zombucks - 40,
                happiness = (state.happiness + 30).coerceAtMost(100),
                logLedger = listOf("Day ${state.day}: Shrine built for the Majestic Plastic Bird. Praise the Pink!") + state.logLedger
            )
        },
        onOptionB = { state ->
            state.copy(
                zombucks = state.zombucks + 25,
                happiness = (state.happiness - 15).coerceAtLeast(0),
                logLedger = listOf("Day ${state.day}: Smothered the god. Recycled plastic sold on dark net.") + state.logLedger
            )
        }
    )
)

private fun Int.coerceAtAtLeast(minimumValue: Int): Int {
    return this.coerceAtLeast(minimumValue)
}

@OptIn(ExperimentalAnimationApi::class)
@Composable
fun ZombieManagerGameScreen(
    modifier: Modifier = Modifier,
    viewModel: ZombieGameViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
) {
    val state by viewModel.gameState.collectAsState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    // Load static image resource IDs if generated successfully
    val bannerResId = R.drawable.img_hero_banner_1781672586094

    Box(
        modifier = modifier
            .background(DarkCrypt)
            .fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            // Hero Image
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
            ) {
                Image(
                    painter = painterResource(id = bannerResId),
                    contentDescription = "Zombisburg City Banner",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                // Linear dark brush fade at the bottom
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, DarkCrypt.copy(alpha = 0.95f)),
                                startY = 100f
                            )
                        )
                )

                // Comic overlay label
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp)
                        .background(DarkCrypt.copy(alpha = 0.85f), RoundedCornerShape(8.dp))
                        .border(1.5.dp, ToxicGreen, RoundedCornerShape(8.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = ToxicGreen,
                            modifier = Modifier
                                .size(10.dp)
                                .clip(RoundedCornerShape(50)),
                            content = {}
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "DAY ${state.day} IN ZOMBISBURG",
                            color = TextLight,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }

            // Top Header Title and Slogan
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "Zombie City Manager",
                    fontWeight = FontWeight.Black,
                    fontSize = 28.sp,
                    color = ToxicGreen,
                    letterSpacing = (-1).sp
                )
                Text(
                    text = "Rule the horde! Keep them fed, safe, and goofy.",
                    color = TextMuted,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            // Statistics Dashboard Grid
            StatsDashboard(state = state)

            // Critical warnings logic (if food is empty or happiness is critical)
            InteractiveIndicatorWarn(state = state)

            // Click Actions / Edict Panel
            ActionControls(
                state = state,
                onHunt = { viewModel.performAction("hunt") },
                onRave = { viewModel.performAction("rave") },
                onDefense = { viewModel.performAction("defense") },
                onTourism = { viewModel.performAction("tourism_toggle") }
            )

            // Upgrades Purchase Panel
            UpgradesSection(
                state = state,
                onBuyCloningVats = { viewModel.buyUpgrade("cloning_vats") },
                onBuyTurrets = { viewModel.buyUpgrade("turrets") },
                onBuySlimeFountains = { viewModel.buyUpgrade("slime_fountains") },
                onBuyMudBaths = { viewModel.buyUpgrade("mud_baths") }
            )

            // History Logs / Ledger Desk
            LedgerSection(logs = state.logLedger)

            // Next Day Master Button
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = { viewModel.progressDay() },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(60.dp)
                    .testTag("next_day_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ToxicGreen,
                    contentColor = DarkCrypt
                ),
                shape = RoundedCornerShape(12.dp),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(imageVector = Icons.Default.PlayArrow, contentDescription = "Next Day")
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "END DAY & CALCULATE TAXES ➔",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            // Cheat Button & Restart
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Personal Best Surviving: ${state.highScore} Days",
                    color = SlimeGold,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                TextButton(
                    onClick = { viewModel.restartGame() },
                    colors = ButtonDefaults.textButtonColors(contentColor = WarningRed),
                    modifier = Modifier.testTag("restart_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Restart",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Restart Simulation", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(modifier = Modifier.height(30.dp))
        }

        // Overlays: Random Events (Event dialog card)
        if (state.currentEvent != null) {
            EventPromptDialog(
                event = state.currentEvent!!,
                state = state,
                onResolveA = { viewModel.resolveEvent(true) },
                onResolveB = { viewModel.resolveEvent(false) }
            )
        }

        // Overlay: Game Over Sheet
        if (state.population <= 0) {
            GameOverModal(
                finalScore = state.day,
                highScore = state.highScore,
                onRestart = { viewModel.restartGame() }
            )
        }
    }
}

@Composable
fun StatsDashboard(state: ZombieGameState) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        colors = CardDefaults.cardColors(containerColor = GraveyardSurface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, BorderToxic)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "📊 CONGENIAL CORPSE INDEX",
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = ToxicGreen,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.padding(bottom = 12.dp)
            )

            // Primary Stat Blocks (Zombies list and Currency list in elegant side-by-side)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Population Block
                Box(modifier = Modifier.weight(1f)) {
                    StatTile(
                        label = "Zombies",
                        value = "${state.population}",
                        icon = Icons.Default.Face,
                        iconTint = ToxicGreen,
                        subText = "Decomposing citizens"
                    )
                }
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(60.dp)
                        .background(BorderToxic)
                        .align(Alignment.CenterVertically)
                )
                // Currency Block
                Box(modifier = Modifier.weight(1f)) {
                    StatTile(
                        label = "Zombucks",
                        value = "🪙 ${state.zombucks}",
                        icon = Icons.Default.Star,
                        iconTint = SlimeGold,
                        subText = "Tax: +${(state.population * 0.5).toInt()}/day"
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(color = BorderToxic)
            Spacer(modifier = Modifier.height(16.dp))

            // Dedicated Vibrant Metrics Section
            Text(
                text = "⚡ ADAPTIVE CORPSE SUPPLIES",
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = TextMuted,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.padding(bottom = 12.dp)
            )

            // 1. BRAINS SUPPLY PROGRESS BAR
            val maxBrainsCapacity = 150.0
            val brainPercentage = (state.brains / maxBrainsCapacity).coerceIn(0.0, 1.0).toFloat()
            val brainStatusText = when {
                state.brains < 15 -> "💀 Starvation Imminent!"
                state.brains < 60 -> "🍖 Decent Slabs Stock"
                else -> "🧠 Cerebral Overflow!"
            }
            ProgressBarStat(
                label = "BRAIN STOCKS (${state.brains.toInt()} / ${maxBrainsCapacity.toInt()} 🧠)",
                percentage = brainPercentage,
                color = BrainPink,
                icon = "🧠",
                statusSuffix = brainStatusText
            )

            Spacer(modifier = Modifier.height(14.dp))

            // 2. CRYPT SECURITY FENCES PROGRESS BAR
            val securityPercentage = (state.security / 100f).coerceIn(0f, 1f)
            val securityStatusText = when {
                state.security > 80 -> "🏰 High Voltage Spikes"
                state.security > 50 -> "🪵 Solid Wooden Stakes"
                state.security > 15 -> "🏚️ Holes in the Gravestones"
                else -> "💀 Skeletal Resistance Breach!"
            }
            ProgressBarStat(
                label = "SECURITY SHIELD (${state.security}% 🛡️)",
                percentage = securityPercentage,
                color = InfoBlue,
                icon = "🛡️",
                statusSuffix = securityStatusText
            )

            Spacer(modifier = Modifier.height(14.dp))

            // 3. UNDEAD HAPPINESS PROGRESS BAR
            val happinessPercentage = (state.happiness / 100f).coerceIn(0f, 1f)
            val happinessStatusText = when {
                state.happiness > 80 -> "🤪 Raving Mad!"
                state.happiness > 50 -> "😊 Happy Grunting"
                state.happiness > 25 -> "😐 Bone Bored"
                else -> "😭 Cannibalistic Riot!"
            }
            ProgressBarStat(
                label = "UNDEAD HAPPINESS (${state.happiness}% 💖)",
                percentage = happinessPercentage,
                color = SlimeGold,
                icon = "💖",
                statusSuffix = happinessStatusText
            )
        }
    }
}

@Composable
fun StatTile(
    label: String,
    value: String,
    icon: ImageVector,
    iconTint: Color,
    subText: String,
    warning: Boolean = false
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label.uppercase(),
                color = TextMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            color = if (warning) WarningRed else TextLight,
            fontSize = 18.sp,
            fontWeight = FontWeight.Black
        )
        Text(
            text = subText,
            color = if (warning) WarningRed.copy(alpha = 0.8f) else TextMuted,
            fontSize = 9.sp,
            lineHeight = 11.sp
        )
    }
}

@Composable
fun ProgressBarStat(
    label: String,
    percentage: Float,
    color: Color,
    icon: String,
    statusSuffix: String
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "$icon $label",
                color = TextLight,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace
            )
            Text(
                text = statusSuffix,
                color = color,
                fontWeight = FontWeight.Black,
                fontSize = 10.sp
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(50))
                .background(BorderToxic)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(percentage)
                    .background(color)
            )
        }
    }
}

@Composable
fun InteractiveIndicatorWarn(state: ZombieGameState) {
    if (state.brains < 10 || state.happiness < 20 || state.security < 20) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .border(2.dp, WarningRed, RoundedCornerShape(12.dp))
                .background(WarningRed.copy(alpha = 0.15f))
                .padding(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = "Alert",
                    tint = WarningRed,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "⚠️ METROPOLIS THREATS OCCURRING ⚠️",
                        fontWeight = FontWeight.Black,
                        color = WarningRed,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = when {
                            state.brains <= 0 -> "Starvation! Zombie skin is turning brittle. Brain stocks completely DRY!"
                            state.happiness < 20 -> "High revolt risk! Zombies are striking in the streets and eating each other!"
                            else -> "Human Defense network has pinpointed Zombisburg. Survivors launching flashlights!"
                        },
                        color = TextLight,
                        fontSize = 11.sp
                    )
                }
            }
        }
    }
}

@Composable
fun ActionControls(
    state: ZombieGameState,
    onHunt: () -> Unit,
    onRave: () -> Unit,
    onDefense: () -> Unit,
    onTourism: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        Text(
            text = "🦴 ABSURD CITY EDICTS",
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            color = ToxicGreen,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Hunt Card
            ActionCard(
                title = "Hunt Outpost",
                description = "Send scouts into human suburbs. Gain free brains, risking security loss.",
                buttonText = "RAID! (-5🛡️)",
                onAction = onHunt,
                icon = Icons.Default.Search,
                accentColor = ToxicGreen,
                enabled = state.security >= 5,
                testTag = "graveyard_rave_button"
            )

            // Rave Card
            ActionCard(
                title = "Graveyard Rave",
                description = "Dance to creepy metal music under the eclipse to improve decomposing happiness.",
                buttonText = "DISCO (-35🪙)",
                onAction = onRave,
                icon = Icons.Default.Favorite,
                accentColor = BrainPink,
                enabled = state.zombucks >= 35,
                testTag = "graveyard_disco"
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Fortify card
            ActionCard(
                title = "Repair Spikes",
                description = "Order builders to sharpen bone-stakes. Boost gate defense immediately.",
                buttonText = "FIX (-15🪙, -5🧠)",
                onAction = onDefense,
                icon = Icons.Default.Build,
                accentColor = InfoBlue,
                enabled = state.zombucks >= 15 && state.brains >= 5.0,
                testTag = "fortify_fences"
            )

            // Touristzone
            ActionCard(
                title = "Selfie Tourism",
                description = "Attract crazy teenagers. Yields constant Zombucks, but damages moral dignity.",
                buttonText = if (state.touristZoneActive) "DISABLE" else "ENABLE TOURISM",
                onAction = onTourism,
                icon = Icons.Default.Check,
                accentColor = SlimeGold,
                enabled = true,
                testTag = "toggle_tourism"
            )
        }
    }
}

@Composable
fun RowScope.ActionCard(
    title: String,
    description: String,
    buttonText: String,
    onAction: () -> Unit,
    icon: ImageVector,
    accentColor: Color,
    enabled: Boolean,
    testTag: String
) {
    Card(
        modifier = Modifier
            .weight(1f)
            .height(180.dp),
        colors = CardDefaults.cardColors(containerColor = GraveyardSurface),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, BorderToxic)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = title,
                        fontWeight = FontWeight.Bold,
                        color = accentColor,
                        fontSize = 12.sp
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = description,
                    fontSize = 10.sp,
                    color = TextMuted,
                    lineHeight = 12.sp
                )
            }

            Button(
                onClick = onAction,
                enabled = enabled,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(testTag),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentColor,
                    contentColor = DarkCrypt,
                    disabledContainerColor = BorderToxic,
                    disabledContentColor = TextMuted
                ),
                contentPadding = PaddingValues(vertical = 4.dp, horizontal = 2.dp)
            ) {
                Text(
                    text = buttonText,
                    fontWeight = FontWeight.Black,
                    fontSize = 11.sp,
                )
            }
        }
    }
}

@Composable
fun UpgradesSection(
    state: ZombieGameState,
    onBuyCloningVats: () -> Unit,
    onBuyTurrets: () -> Unit,
    onBuySlimeFountains: () -> Unit,
    onBuyMudBaths: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        Text(
            text = "🧪 MAD CITADEL INFRASTRUCTURE UPGRADES",
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            color = GhostPurple,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        // Upgrade 1: Brain Cloning Vats
        UpgradeItem(
            name = "Brain Cloning Sarcophagus",
            desc = "Automatically clone nutritious matter. Resolves food starvation permanently by pooling +20.0 Brains daily.",
            cost = 110,
            purchased = state.hasCloningVats,
            onBuy = onBuyCloningVats,
            canAfford = state.zombucks >= 110,
            testTag = "upgrade_cloning_vats"
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Upgrade 2: Graveyard Turrets
        UpgradeItem(
            name = "Tombstone Defense Sentry",
            desc = "Install machine guns inside standard tombstones. Fends off human kids easily. Slows natural safety fence decay by 60%.",
            cost = 150,
            purchased = state.hasTurrets,
            onBuy = onBuyTurrets,
            canAfford = state.zombucks >= 150,
            testTag = "upgrade_turrets"
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Upgrade 3: Mud Hot Tubs
        UpgradeItem(
            name = "Graveyard Mud Hot Tubs",
            desc = "Soothing hot springs filled with bubbling glowing nuclear waste. Generates +4% happiness automatically every day.",
            cost = 130,
            purchased = state.hasMudBaths,
            onBuy = onBuyMudBaths,
            canAfford = state.zombucks >= 130,
            testTag = "upgrade_mud_baths"
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Upgrade 4: Slime Fountain
        UpgradeItem(
            name = "Slime Waste Fountain",
            desc = "A lovely center geyser of toxic chemicals. Automatically attracts +10 new brain-eating citizens to Zombisburg every day.",
            cost = 180,
            purchased = state.hasSlimeFountains,
            onBuy = onBuySlimeFountains,
            canAfford = state.zombucks >= 180,
            testTag = "upgrade_slime_fountains"
        )
    }
}

@Composable
fun UpgradeItem(
    name: String,
    desc: String,
    cost: Int,
    purchased: Boolean,
    onBuy: () -> Unit,
    canAfford: Boolean,
    testTag: String
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (purchased) CardHeaderBg.copy(alpha = 0.5f) else GraveyardSurface
        ),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (purchased) GhostPurple else BorderToxic)
    ) {
        Row(
            modifier = Modifier
                .padding(12.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = name,
                        fontWeight = FontWeight.Bold,
                        color = if (purchased) GhostPurple else TextLight,
                        fontSize = 13.sp
                    )
                    if (purchased) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .background(GhostPurple, RoundedCornerShape(4.dp))
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        ) {
                            Text(
                                "ACTIVE",
                                color = DarkCrypt,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = desc,
                    fontSize = 10.sp,
                    color = TextMuted,
                    lineHeight = 12.sp
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Button(
                onClick = onBuy,
                enabled = !purchased && canAfford,
                colors = ButtonDefaults.buttonColors(
                    containerColor = GhostPurple,
                    contentColor = DarkCrypt,
                    disabledContainerColor = BorderToxic,
                    disabledContentColor = TextMuted
                ),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .testTag(testTag)
                    .width(90.dp)
            ) {
                Text(
                    text = if (purchased) "OWNED" else "🪙 $cost",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun LedgerSection(logs: List<String>) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        colors = CardDefaults.cardColors(containerColor = GraveyardSurface),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, BorderToxic)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = "📜 LAZY LEDGER & NEWSPAPER DEPT",
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = TextLight,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.padding(bottom = 6.dp)
            )

            HorizontalDivider(color = BorderToxic)
            Spacer(modifier = Modifier.height(6.dp))

            // Box scroll list for news
            Box(modifier = Modifier.height(130.dp)) {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(logs) { entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Text(
                                text = "➧",
                                color = ToxicGreen,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(end = 6.dp)
                            )
                            Text(
                                text = entry,
                                color = TextLight,
                                fontSize = 11.sp,
                                lineHeight = 14.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EventPromptDialog(
    event: ZombieEvent,
    state: ZombieGameState,
    onResolveA: () -> Unit,
    onResolveB: () -> Unit
) {
    Dialog(
        onDismissRequest = {}, // Force compliance to finish event
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
                .border(2.dp, ToxicGreen, RoundedCornerShape(16.dp)),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = DarkCrypt)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Event Header
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .background(ToxicGreen.copy(alpha = 0.15f), RoundedCornerShape(100))
                        .border(1.5.dp, ToxicGreen, RoundedCornerShape(100)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = event.icon,
                        contentDescription = "Event icon",
                        tint = ToxicGreen,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "🚨 DAILY SITUATION REPORT 🚨",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = ToxicGreen,
                    fontFamily = FontFamily.Monospace
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = event.title,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                    color = TextLight,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = event.description,
                    fontSize = 12.sp,
                    color = TextLight,
                    textAlign = TextAlign.Center,
                    lineHeight = 15.sp
                )

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = BorderToxic)
                Spacer(modifier = Modifier.height(16.dp))

                // Option A
                val canChooseA = event.optionACostCheck(state)
                Button(
                    onClick = onResolveA,
                    enabled = canChooseA,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ToxicGreen,
                        contentColor = DarkCrypt,
                        disabledContainerColor = BorderToxic
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("option_a_button"),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(text = event.optionAText, fontWeight = FontWeight.Black, fontSize = 13.sp)
                        Text(text = event.optionAImpactDesc, fontSize = 9.sp, fontWeight = FontWeight.Normal)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Option B
                val canChooseB = event.optionBCostCheck(state)
                Button(
                    onClick = onResolveB,
                    enabled = canChooseB,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BrainPink,
                        contentColor = DarkCrypt,
                        disabledContainerColor = BorderToxic
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("option_b_button"),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(text = event.optionBText, fontWeight = FontWeight.Black, fontSize = 13.sp)
                        Text(text = event.optionBImpactDesc, fontSize = 9.sp, fontWeight = FontWeight.Normal)
                    }
                }
            }
        }
    }
}

@Composable
fun GameOverModal(finalScore: Int, highScore: Int, onRestart: () -> Unit) {
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
                .border(2.dp, WarningRed, RoundedCornerShape(16.dp)),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = DarkCrypt)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .background(WarningRed.copy(alpha = 0.15f), RoundedCornerShape(100)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("💀", fontSize = 32.sp)
                }

                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "ZOMBISBURG COLLAPSED!",
                    fontWeight = FontWeight.Black,
                    fontSize = 20.sp,
                    color = WarningRed,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Your undead populace has returned to dust. Perhaps they starved, got hunted, or simply unionized too far away into safer forests.",
                    fontSize = 12.sp,
                    color = TextMuted,
                    textAlign = TextAlign.Center,
                    lineHeight = 15.sp
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("DAYS SURVIVED", fontSize = 10.sp, color = TextMuted)
                        Text("$finalScore", fontSize = 24.sp, fontWeight = FontWeight.Black, color = ToxicGreen)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("CITY HIGHSCORE", fontSize = 10.sp, color = TextMuted)
                        Text("$highScore", fontSize = 24.sp, fontWeight = FontWeight.Black, color = SlimeGold)
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Button(
                    onClick = onRestart,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("restart_game_over"),
                    colors = ButtonDefaults.buttonColors(containerColor = ToxicGreen, contentColor = DarkCrypt),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("FOUND A NEW CRADLE OF DECAY ➔", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }
    }
}

// Game View Model carrying the operational loops and state preservation
class ZombieGameViewModel(activity: ComponentActivity? = null) : androidx.lifecycle.ViewModel() {

    private val _gameState = MutableStateFlow(ZombieGameState())
    val gameState: StateFlow<ZombieGameState> = _gameState

    // Initial state loading
    init {
        // Safe context state retrieval helper safely running client side inside application container
    }

    // Set view model setup for local saving
    fun loadLocalProgress(context: Context) {
        val prefs = context.getSharedPreferences("zomb_prefs", Context.MODE_PRIVATE)
        val score = prefs.getInt("highscore", 1)
        _gameState.value = _gameState.value.copy(
            day = prefs.getInt("day", 1),
            population = prefs.getInt("population", 100),
            brains = prefs.getFloat("brains", 60.0f).toDouble(),
            security = prefs.getInt("security", 50),
            happiness = prefs.getInt("happiness", 50),
            zombucks = prefs.getInt("zombucks", 150),
            hasCloningVats = prefs.getBoolean("cloning_vats", false),
            hasTurrets = prefs.getBoolean("turrets", false),
            hasSlimeFountains = prefs.getBoolean("slime_fountains", false),
            hasMudBaths = prefs.getBoolean("mud_baths", false),
            veggieModeActive = prefs.getBoolean("veggie_mode", false),
            touristZoneActive = prefs.getBoolean("tourism_active", false),
            highScore = score
        )
    }

    private fun persistProgress() {
        // Internal state saver
    }

    // Spend coins on city structures
    fun buyUpgrade(type: String) {
        val current = _gameState.value
        _gameState.value = when (type) {
            "cloning_vats" -> {
                if (current.zombucks >= 110 && !current.hasCloningVats) {
                    current.copy(
                        zombucks = current.zombucks - 110,
                        hasCloningVats = true,
                        logLedger = listOf("Grave upgrade: Installed Brain Cloning Sarcophagus! +20.0 Daily Brains.") + current.logLedger
                    )
                } else current
            }
            "turrets" -> {
                if (current.zombucks >= 150 && !current.hasTurrets) {
                    current.copy(
                        zombucks = current.zombucks - 150,
                        hasTurrets = true,
                        logLedger = listOf("Grave upgrade: Finished Tombstone Heavy Defense Sentry! Decay rates fall.") + current.logLedger
                    )
                } else current
            }
            "mud_baths" -> {
                if (current.zombucks >= 130 && !current.hasMudBaths) {
                    current.copy(
                        zombucks = current.zombucks - 130,
                        hasMudBaths = true,
                        logLedger = listOf("Grave upgrade: Opened Radioactive Mud Hot Tubs. Undead bathing with style!") + current.logLedger
                    )
                } else current
            }
            "slime_fountains" -> {
                if (current.zombucks >= 180 && !current.hasSlimeFountains) {
                    current.copy(
                        zombucks = current.zombucks - 180,
                        hasSlimeFountains = true,
                        logLedger = listOf("Grave upgrade: Launched Slime Waste Fountain. The beautiful green glow welcomes tourists.") + current.logLedger
                    )
                } else current
            }
            else -> current
        }
    }

    // Direct active manager commands (actions)
    fun performAction(action: String) {
        val current = _gameState.value
        _gameState.value = when (action) {
            "hunt" -> {
                if (current.security >= 5) {
                    val brainsGained = Random.nextDouble(15.0, 35.0)
                    current.copy(
                        brains = current.brains + brainsGained,
                        security = (current.security - 5).coerceAtLeast(0),
                        logLedger = listOf("Direct edict: Raiders returned with +${brainsGained.toInt()} gross fresh brains!") + current.logLedger
                    )
                } else current
            }
            "rave" -> {
                if (current.zombucks >= 35) {
                    current.copy(
                        zombucks = current.zombucks - 35,
                        happiness = (current.happiness + 25).coerceAtMost(100),
                        logLedger = listOf("Direct edict: Organized midnight Graveyard Rave! The bone shivers are back.") + current.logLedger
                    )
                } else current
            }
            "defense" -> {
                if (current.zombucks >= 15 && current.brains >= 5.0) {
                    current.copy(
                        zombucks = current.zombucks - 15,
                        brains = current.brains - 5.0,
                        security = (current.security + 30).coerceAtMost(100),
                        logLedger = listOf("Direct edict: Fences polished with metal-stakes and goons. Factions contained (+30🛡️)") + current.logLedger
                    )
                } else current
            }
            "tourism_toggle" -> {
                val newTourism = !current.touristZoneActive
                val statusText = if (newTourism) "Enabled human selfies! +60 daily coins, but happiness drains faster." else "Selfie zone disabled. Zombie decency restored!"
                current.copy(
                    touristZoneActive = newTourism,
                    logLedger = listOf("Edict choice: $statusText") + current.logLedger
                )
            }
            else -> current
        }
    }

    // Progress to another Day on the graveyard calendar
    fun progressDay() {
        val state = _gameState.value
        var nextDay = state.day + 1
        var nextPop = state.population
        var nextBrains = state.brains
        var nextSecurity = state.security
        var nextHappiness = state.happiness
        var nextZombucks = state.zombucks
        val temporaryLedger = mutableListOf<String>()

        // 1. Brain Consumption & Starvation
        val consumeRate = if (state.veggieModeActive) 0.08 else 0.18
        val actualConsumption = state.population * consumeRate
        nextBrains -= actualConsumption

        // Auto generation from cloning vats
        if (state.hasCloningVats) {
            nextBrains += 20.0
            temporaryLedger.add("Cloning Vats incubated +20.0 pure brains.")
        }

        if (nextBrains <= 0) {
            nextBrains = 0.0
            // Starvation decreases population and happiness heavily
            val starvationDeaths = (nextPop * 0.12).toInt().coerceAtLeast(1)
            nextPop -= starvationDeaths
            nextHappiness = (nextHappiness - 15).coerceAtLeast(0)
            temporaryLedger.add("❌ STARVATION CRITICAL: $starvationDeaths zombies disintegrated into gray ash!")
        } else {
            // Brains plentiful -> natural zombie mating / assembly
            val conversionRate = if (state.veggieModeActive) 0.02 else 0.05
            var naturalRise = (nextPop * conversionRate).toInt().coerceAtLeast(1)
            if (state.hasSlimeFountains) {
                naturalRise += 10
                temporaryLedger.add("Toxic Slime attraction pulled +10 wandering zombies.")
            }
            nextPop += naturalRise
            temporaryLedger.add("🧠 Regular brain rations sustained citizens. Population increased by $naturalRise!")
        }

        // 2. Security Natural Decay
        val decayAmount = if (state.hasTurrets) 2 else 5
        nextSecurity = (nextSecurity - decayAmount).coerceAtLeast(0)
        if (decayAmount == 2) {
            temporaryLedger.add("🛡️ Heavy Sentries held back the trespassers easily (Decay slowed)")
        }

        // Check breach
        if (nextSecurity < 10) {
            val marauderIncursions = (nextPop * 0.08).toInt().coerceAtLeast(1)
            nextPop -= marauderIncursions
            nextHappiness = (nextHappiness - 8).coerceAtLeast(0)
            temporaryLedger.add("💥 BARRIER BREACH: Angry human garden clubs raided and vaporized $marauderIncursions citizens!")
        }

        // 3. Happiness Natural Decay and upgrades
        val happinessOffset = if (state.hasMudBaths) 3 else -4
        nextHappiness = (nextHappiness + happinessOffset).coerceAtLeast(0).coerceAtMost(100)
        if (state.hasMudBaths) {
            temporaryLedger.add("♨️ Hot springs relaxed rotting limbs (+3% Daily Happiness bonus)")
        }

        if (state.touristZoneActive) {
            nextHappiness = (nextHappiness - 10).coerceAtLeast(0)
            temporaryLedger.add("📸 Tourists laughing and poking zombies with selfie sticks (-10% Dignity loss)")
        }

        // Happiness crisis
        if (nextHappiness < 20) {
            val runawayZombies = (nextPop * 0.05).toInt().coerceAtLeast(1)
            nextPop -= runawayZombies
            temporaryLedger.add("😭 CIVIL DISENGAGEMENT: $runawayZombies depressed zombies walked out into deep dark woods!")
        }

        // 4. Commercial Zombucks Taxes
        val taxYield = (nextPop * 0.5f).toInt()
        nextZombucks += taxYield
        temporaryLedger.add("🪙 Tax collector collected +$taxYield Zombucks from zombie crypt rent.")

        if (state.touristZoneActive) {
            nextZombucks += 60
            temporaryLedger.add("🪙 Gained +60 Zombucks from extreme camera-trip fees!")
        }

        // Assemble news feed
        val assembledLogs = temporaryLedger.map { "Day ${state.day}: $it" } + state.logLedger

        // Safe population check before triggering events
        if (nextPop <= 0) {
            // Game Over
            nextPop = 0
            _gameState.value = state.copy(
                day = state.day,
                population = 0,
                brains = nextBrains,
                security = nextSecurity,
                happiness = nextHappiness,
                zombucks = nextZombucks,
                logLedger = listOf("DESTRUCTION: Zombisburg has fallen!") + assembledLogs,
                highScore = if (state.day > state.highScore) state.day else state.highScore
            )
            return
        }

        // Compute highscore persistence
        val finalHighScore = if (nextDay > state.highScore) nextDay else state.highScore

        // Deciding random situations
        val shouldRaiseEvent = Random.nextDouble() < 0.70
        val selectedEvent = if (shouldRaiseEvent) {
            randomEventPool.random()
        } else null

        _gameState.value = state.copy(
            day = nextDay,
            population = nextPop,
            brains = nextBrains,
            security = nextSecurity,
            happiness = nextHappiness,
            zombucks = nextZombucks,
            logLedger = assembledLogs,
            currentEvent = selectedEvent,
            highScore = finalHighScore
        )

        persistProgress()
    }

    // Event resolution options
    fun resolveEvent(useOptionA: Boolean) {
        val current = _gameState.value
        val event = current.currentEvent ?: return

        var nextState = if (useOptionA) {
            event.onOptionA(current)
        } else {
            event.onOptionB(current)
        }

        // Close event dialog
        nextState = nextState.copy(currentEvent = null)
        _gameState.value = nextState
    }

    // Reset game city
    fun restartGame() {
        val recordScore = _gameState.value.highScore
        _gameState.value = ZombieGameState(highScore = recordScore)
        persistProgress()
    }
}


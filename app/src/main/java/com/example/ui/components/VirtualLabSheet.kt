package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Biotech
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.admin.RemoteAppConfig
import com.example.ui.theme.BiologyAccent
import com.example.ui.theme.PhysicsAccent

private enum class BioLabKind(val label: String) {
    HEART("Human Heart"),
    CELL("Cell Structure"),
    DNA("DNA Helix 3D"),
}

@Composable
fun VirtualLabScreen(
    isHindi: Boolean,
    remoteConfig: RemoteAppConfig = RemoteAppConfig(),
    onOpenRecharge: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    BackHandler(onBack = onDismiss)

    var selectedTab by remember { mutableIntStateOf(0) } // 0=Bio, 1=Chem 3D, 2=Physics, 3=AI Lab
    var bioLab by remember { mutableStateOf(BioLabKind.HEART) }
    var physicsLab by remember { mutableStateOf(PhysicsLabKind.OHMS_LAW) }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("virtual_lab_screen"),
    ) {
        Column(modifier = Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("virtual_lab_close_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Close Virtual Lab",
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isHindi) "3D इंटरएक्टिव वर्चुअल लैब" else "3D Interactive Virtual Lab",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = if (isHindi) "Biology, Chemistry 3D, Physics + AI वर्कफ़्लो" else "Touch-rotate 3D models + AI topic workflows",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Modern M3 PrimaryTabRow (4 tabs)
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Bio", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    icon = { Icon(Icons.Rounded.Biotech, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("virtual_lab_tab_biology"),
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Chem 3D", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    icon = { Icon(Icons.Rounded.Hub, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("virtual_lab_tab_chemistry"),
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("Physics", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    icon = { Icon(Icons.Rounded.Science, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("virtual_lab_tab_physics"),
                )
                Tab(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    text = { Text("AI Lab", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    icon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("virtual_lab_tab_ai"),
                )
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (selectedTab) {
                    0 -> {
                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(BioLabKind.entries) { kind ->
                                    FilterChip(
                                        selected = bioLab == kind,
                                        onClick = { bioLab = kind },
                                        label = { Text(kind.label) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = BiologyAccent,
                                            selectedLabelColor = Color.White,
                                        ),
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    )
                                }
                            }
                        }
                        item {
                            when (bioLab) {
                                BioLabKind.HEART -> HeartLabCard()
                                BioLabKind.CELL -> CellLabCard()
                                BioLabKind.DNA -> DnaLabCard()
                            }
                        }
                    }

                    1 -> {
                        item { VseprMolecule3DLabCard() }
                    }

                    2 -> {
                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(PhysicsLabKind.entries) { kind ->
                                    FilterChip(
                                        selected = physicsLab == kind,
                                        onClick = { physicsLab = kind },
                                        label = { Text(kind.label) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = PhysicsAccent,
                                            selectedLabelColor = Color.White,
                                        ),
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    )
                                }
                            }
                        }
                        item {
                            when (physicsLab) {
                                PhysicsLabKind.OHMS_LAW -> OhmsLawLabCard()
                                PhysicsLabKind.OPTICS -> ThinLensOpticsLabCard()
                                PhysicsLabKind.PROJECTILE -> ProjectileMotionLabCard()
                            }
                        }
                    }

                    else -> {
                        item {
                            VirtualLabAiPanel(
                                isHindi = isHindi,
                                remoteConfig = remoteConfig,
                                onOpenRecharge = onOpenRecharge,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun LabMetricPill(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Text(value, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

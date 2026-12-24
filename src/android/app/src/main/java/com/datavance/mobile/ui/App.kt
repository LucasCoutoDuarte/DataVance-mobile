package com.datavance.mobile.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Functions
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.datavance.mobile.R
import com.datavance.mobile.core.Analysis
import com.datavance.mobile.drive.rememberDriveController
import kotlinx.coroutines.launch

private enum class Tab(val label: String, val icon: ImageVector) {
    Anova("ANOVA", Icons.Outlined.BarChart),
    Descriptive("Descritiva", Icons.Outlined.Functions),
    Regression("Regressão", Icons.AutoMirrored.Outlined.ShowChart),
    Drive("Drive", Icons.Outlined.Cloud),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DataVanceApp() {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    // Screen states live here so input and results survive switching tabs
    val anova = remember { AnovaState() }
    val descriptive = remember { DescriptiveState() }
    val regression = remember { RegressionState() }
    val drive = rememberDriveController()
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(drive.message) {
        drive.message?.let {
            snackbar.showSnackbar(it, withDismissAction = true, duration = SnackbarDuration.Long)
            drive.message = null
        }
    }

    // A saved analysis goes back to its own tab and is calculated again from the saved data
    fun open(a: Analysis) {
        when (a) {
            is Analysis.Anova -> {
                anova.input = a.input; anova.design = a.design; anova.test = a.test; anova.alpha = a.alpha
                tab = Tab.Anova.ordinal
                scope.launch { anova.compute() }
            }
            is Analysis.Descriptive -> {
                descriptive.input = a.input; descriptive.name = a.variable
                tab = Tab.Descriptive.ordinal
                scope.launch { descriptive.compute() }
            }
            is Analysis.Regression -> {
                regression.input = a.input; regression.degree = a.degree
                tab = Tab.Regression.ordinal
                scope.launch { regression.compute() }
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            CenterAlignedTopAppBar(title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painterResource(R.mipmap.ic_launcher),
                        contentDescription = null,
                        modifier = Modifier.size(28.dp).clip(CircleShape),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("DataVance", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                }
            })
        },
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t.ordinal,
                        onClick = { tab = t.ordinal },
                        icon = { Icon(t.icon, contentDescription = null) },
                        label = { Text(t.label) },
                    )
                }
            }
        },
    ) { padding ->
        val modifier = Modifier.padding(padding)
        when (Tab.entries[tab]) {
            Tab.Anova -> AnovaScreen(anova, drive, modifier)
            Tab.Descriptive -> DescriptiveScreen(descriptive, drive, modifier)
            Tab.Regression -> RegressionScreen(regression, drive, modifier)
            Tab.Drive -> DriveScreen(drive, ::open, modifier)
        }
    }
}

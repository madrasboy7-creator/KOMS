package com.koms.app.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.koms.app.R

/**
 * Single role-based Navigation Compose host for KOMS.
 * Feature screens for each of the five portals will be attached in subsequent phases.
 */
@Composable
fun KomsNavHost(
    viewModel: KomsRootViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()

    Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = uiState.startDestination,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            composable<KomsRoute.PublicPortal> {
                PortalPlaceholder(label = stringResource(id = R.string.app_name))
            }
            composable<KomsRoute.StudentPortal> {
                PortalPlaceholder(label = "KOMS")
            }
            composable<KomsRoute.SeniorPortal> {
                PortalPlaceholder(label = "KOMS")
            }
            composable<KomsRoute.MasterPortal> {
                PortalPlaceholder(label = "KOMS")
            }
            composable<KomsRoute.GrandMasterPortal> {
                PortalPlaceholder(label = "KOMS")
            }
        }
    }
}

@Composable
private fun PortalPlaceholder(label: String) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.headlineMedium,
        )
    }
}

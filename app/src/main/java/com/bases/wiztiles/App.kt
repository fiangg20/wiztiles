package com.bases.wiztiles

import androidx.activity.compose.BackHandler
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun WizApp(vm: AppViewModel = viewModel()) {
    var tab by rememberSaveable { mutableStateOf(0) }
    var editing by rememberSaveable { mutableStateOf<Int?>(null) }
    val snack = remember { SnackbarHostState() }

    val msg = vm.message
    LaunchedEffect(msg) {
        if (msg != null) {
            snack.showSnackbar(msg)
            vm.message = null
        }
    }

    BackHandler(enabled = editing != null) { editing = null }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snack) },
        bottomBar = {
            if (editing == null) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    NavigationBarItem(
                        selected = tab == 0,
                        onClick = { tab = 0 },
                        icon = { Icon(painterResource(R.drawable.ic_bulb), contentDescription = null) },
                        label = { Text("Devices") },
                    )
                    NavigationBarItem(
                        selected = tab == 1,
                        onClick = { tab = 1 },
                        icon = { Icon(painterResource(R.drawable.ic_grid), contentDescription = null) },
                        label = { Text("Tiles") },
                    )
                }
            }
        },
    ) { padding ->
        val ed = editing
        when {
            ed != null -> SlotEditor(vm, ed, padding) { editing = null }
            tab == 0 -> DevicesScreen(vm, padding)
            else -> TilesScreen(vm, padding) { editing = it }
        }
    }
}

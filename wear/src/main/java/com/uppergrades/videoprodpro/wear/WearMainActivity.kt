package com.uppergrades.videoprodpro.wear

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.viewmodel.compose.viewModel
import com.uppergrades.videoprodpro.wear.ui.WearCompanionApp
import com.uppergrades.videoprodpro.wear.ui.WearRemoteViewModel
import com.uppergrades.videoprodpro.wear.ui.theme.VideoProdProWearTheme

class WearMainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            VideoProdProWearTheme {
                val remoteViewModel: WearRemoteViewModel = viewModel(
                    factory = WearRemoteViewModel.factory(application),
                )
                WearCompanionApp(viewModel = remoteViewModel)
            }
        }
    }
}

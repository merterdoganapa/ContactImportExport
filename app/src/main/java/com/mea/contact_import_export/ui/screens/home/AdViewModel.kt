package com.mea.contact_import_export.ui.screens.home

import androidx.lifecycle.ViewModel
import com.mea.contact_import_export.data.AdManager
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class AdViewModel @Inject constructor(
    val ads: AdManager
) : ViewModel()

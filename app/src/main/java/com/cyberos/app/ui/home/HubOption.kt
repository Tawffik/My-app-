package com.cyberos.app.ui.home

/**
 * One entry in the Home "More" grid. New options (Blogs and Links, Target Radar, ...)
 * are added to the list built in CyberOSApp; HomeScreen needs no change per option.
 */
data class HubOption(
    val id: String,
    val title: String,
    val subtitle: String,
    val onClick: () -> Unit
)

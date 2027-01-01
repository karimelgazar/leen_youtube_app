package app.leen.data

// Every rule about who may watch what, as plain functions with no Android code.

fun AppState.withProfile(profile: Profile): AppState =
    if (profiles.any { it.id == profile.id }) {
        copy(profiles = profiles.map { if (it.id == profile.id) profile else it })
    } else {
        copy(profiles = profiles + profile)
    }

/** Makes exactly [children] have this channel. */
fun AppState.withChannelFor(channel: Channel, children: Set<String>): AppState = editProfiles { profile ->
    val others = profile.channels.filter { it.id != channel.id }
    when {
        profile.id !in children -> profile.copy(channels = others)
        others.size < profile.channels.size -> profile
        else -> profile.copy(channels = profile.channels + channel)
    }
}

/** Fills in the picture and name of a channel wherever it is already approved. */
fun AppState.withChannelDetails(channel: Channel): AppState = editProfiles { profile ->
    profile.copy(channels = profile.channels.map { if (it.id == channel.id) channel else it })
}

/** Makes exactly [children] have this single video. Approving also un-hides it. */
fun AppState.withVideoFor(video: Video, children: Set<String>): AppState = editProfiles { profile ->
    val others = profile.videos.filter { it.id != video.id }
    if (profile.id in children) {
        profile.copy(
            videos = if (others.size < profile.videos.size) profile.videos else listOf(video) + profile.videos,
            hiddenVideos = profile.hiddenVideos.filter { it.id != video.id },
        )
    } else {
        profile.copy(videos = others)
    }
}

/** Makes exactly [children] never see this video, even from an approved channel. */
fun AppState.withVideoHiddenFor(video: Video, children: Set<String>): AppState = editProfiles { profile ->
    val others = profile.hiddenVideos.filter { it.id != video.id }
    if (profile.id in children) {
        profile.copy(hiddenVideos = listOf(video) + others, videos = profile.videos.filter { it.id != video.id })
    } else {
        profile.copy(hiddenVideos = others)
    }
}

private fun AppState.editProfiles(edit: (Profile) -> Profile) = copy(profiles = profiles.map(edit))

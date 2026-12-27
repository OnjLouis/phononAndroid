#pragma once

typedef struct {
    float speed;
    float audio_ms;
    float elapsed_ms;
} PlaybackPace;

static void adapt_pace(PlaybackPace *pace, float audio_ms, float elapsed_ms) {
    const float floor_speed = 1.5f;
    const float window_ms = 240.f;
    const float deficit_ms = 24.f;
    const float reserve = .94f;
    if (pace->speed <= floor_speed) return;
    pace->audio_ms += audio_ms;
    pace->elapsed_ms += elapsed_ms;
    if (pace->elapsed_ms < window_ms) return;

    // Only back off when the model is consuming the player's headroom.
    // Never speed up mid-sentence; each new request starts at the user's rate.
    if (pace->elapsed_ms - pace->audio_ms / pace->speed > deficit_ms) {
        float sustainable = reserve * pace->audio_ms / pace->elapsed_ms;
        pace->speed = sustainable < floor_speed ? floor_speed : sustainable;
    }
    pace->elapsed_ms = 0;
    pace->audio_ms = 0;
}

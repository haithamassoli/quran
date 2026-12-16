# Mobile reminder audio

Every bundled clip is under 30 seconds, so iOS can play it as a notification sound, and none needs a network
connection. Android plays the originals from `apps/android/src/main/res/raw`. The iOS copies in
`apps/ios/iosApp/Sounds` are mono IMA4 CAF at 24 kHz (`afconvert -f caff -d ima4@24000 -c 1`).

## Glassify

The adhan recordings, the seven tones and the spoken adhkar come from the Android version of
[Glassify](https://play.google.com/store/apps/details?id=com.mahmoudzadah.glassifywidgets), version 1.7.2.
The project owner reported permission to use them in charitable religious projects. That permission is separate
from the OpenDua licence below. The Android files are Glassify's Ogg files, byte for byte. Glassify ships the
adhans and tones as plain assets and the spoken clips inside an encrypted archive (`assets/data/sfx.dat`).

| Resource | Glassify file |
| --- | --- |
| adhan_mishary, adhan_qatami, adhan_suraihi | sound/adhan/adhan-mishary, adhan-qatami, adhan-suraihi |
| tone_01 … tone_07 | sound/tone/tone-01 … tone-07 |
| dhikr_morning, dhikr_evening | sound/voice/azkar-morning, azkar-evening |
| dhikr_after, dhikr_sleep, dhikr_friday | sound/voice/after-prayer, night-sleep, jumuah-salawat |
| dhikr_before, dhikr_iqama | sound/voice/prayer-pre, prayer-iqama |
| dhikr_salawat, dhikr_salawat_2 … _8 | sound/voice/azkar-salawat, azkar-salawat-2 … -8 |
| dhikr_tasbih, dhikr_tasbih_2, _3 | sound/voice/azkar-tasbih, azkar-tasbih-2, -3 |
| dhikr_istighfar, dhikr_istighfar_2 | sound/voice/azkar-istighfar, azkar-istighfar-2 |
| prayer_fajr, prayer_dhuhr, prayer_asr, prayer_maghrib, prayer_isha | sound/voice/prayer-fajr, -duhr, -asr, -maghrib, -isha |

The numbered takes of one dhikr rotate through the day (`spokenClip` in `DailyAlerts.kt`). «حسب الصلاة» plays
the `prayer_` clip of each prayer instead of an adhan. Glassify also offers full-length adhans that it downloads
on demand. They run for minutes, longer than iOS allows a notification sound, and are not bundled.

## OpenDua

Glassify has no clip for the daily dua or the Wasilah, so these two keep a recitation by Muhammad Jumah for
OpenDua. The [Hisn al-Muslim audio archive, v0.0.3](https://audio.opendua.org/hisn/v0.0.3/opendua-audio-hisn-v0.0.3.zip)
is distributed under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/), and
[OpenDua’s audio licence](https://opendua.org/licence/audio) permits offline use and conversion. The Android MP3s
were remuxed without metadata. The daily dua text rotates independently of the recorded supplication.

| Resource | Source track |
| --- | --- |
| dhikr_dua, dhikr_wasilah | OD-095, OD-025 |

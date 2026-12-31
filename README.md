# Phonon for Android

Phonon gives TalkBack and other Android text-to-speech apps 107 offline
voices in English, French, German, Spanish and Portuguese. English character
voices are included. It uses Android's speaking rate and pitch controls;
100% is normal speed and faster requests can reach up to three times normal.

## App support and voice requests

Think of this app as the shopkeeper and Gradium as the maker. We make
Gradium's voices available on this platform and help when they don't work
here. Gradium makes the speech models and decides what to add to them.

- Report problems with installation, downloads, accessibility, voice imports,
  or playback in [this app's GitHub issues](https://github.com/OnjLouis/phononAndroid/issues).
- Request new voices, languages, or expressive and emotional speaking styles
  through [Gradium's Phonon feedback form](https://gradium.ai/feedback?product=on-device-tts&type=improvement).

## What's new in 2.0.16

Fixed a crash on opening Phonon when no accessibility service is enabled.
The app still announces voice preparation and readiness with TalkBack.

## What's new in 2.0.14

Full slash dates now use local month names or the usual spoken date form in all 15 languages. For ambiguous dates, US English reads month first and UK English reads day first. Polish scores and ratios use clearer number endings.

Short calendar dates such as Mon 28 Dec are expanded in context. Portuguese voices read plain hundreds and thousands more reliably.

## What's new in 2.0.13

German voices read take numbers and recording filenames more reliably. Common fractions before units, ratios and scores have clearer readings in more languages. Korean and Japanese voices no longer treat the hyphen in supported recording labels as a minus sign. Swedish technical names and sentence breaks around abbreviations and decimals have also improved.

## What's new in 2.0.12

- French voices now spell out list positions such as 11 sur 33 to help prevent skipped or repeated numbers.
- You can ignore system pitch changes. At high rates, speech can slow down slightly to reduce crackling. Repeated navigation cues can reuse recent audio.
- If Phonon is not the preferred engine, choosing a system voice opens Android text-to-speech settings.

## What's new in 2.0.11

- Choose App language on the main screen to change menus and Help independently
  of the speaking voice. The default follows Android.
- All ten downloadable languages now read emoji names. Arabic spelling includes
  vowel marks and the name of raa. Arabic and French pronunciation has improved.
- Phonon keeps the two most recently used speech models ready for faster changes
  between languages and releases the spare model when memory is low.

## What's new in 2.0.10

English voices now distinguish scores from times, read fractions in context
and speak compact durations and energy units. For example, a score of 13:00
reads as "thirteen to zero" and 1m 39s as "one minute thirty-nine seconds".
When a longer request starts slowly, Phonon can buffer a little more speech
before playback to reduce the risk of interruptions.

## What's new in 2.0.9

Added **Reading fallback voice** for mixed-language speech. With a language
and voice selected, Phonon can switch when Android sends language tags or
the other language uses a distinct script. It does not guess which language
an untagged passage uses when both languages share a script. The setting is
off by default and does not change TalkBack's selected engine.

UK English also says "and" in numbers such as 356 and 2026 in ordinary
sentences. US English is unchanged. Phonon announces preparation status
changes without repeating progress updates.

## What's new in 2.0.7

Clearer English numbers and 24-hour times. UK English voices now say
"one hundred and five", and US English voices keep "one hundred five".
Word highlighting still follows the original number in compatible reading
apps. Selected English pronunciations and Arabic character echo also improve.
No new voice downloads are required.

## What's new in 2.0.6

Improved how TalkBack and other apps read individual letters and digits in
all 15 supported languages. This includes Polish accented letters and
digits. Words and numbers read as part of a passage are unchanged. Thanks to
[Hubert Meyer](https://github.com/OnjLouis/phononNVDA/issues/10) for testing
the Polish pronunciations.

## What's new in 2.0.5

Long passages read by the built-in Freya voice at 300% are less likely to
break up. Other voices and speaking rates are unchanged.

## What's new in 2.0.4

Arabic speech now names hamza above alif when the character is read on its
own. Ordinary Arabic words are unchanged.

## What's new in 2.0.3

Five new built-in English voices: Reuben and Tilly (UK), and Sterling,
Marlowe and Brooklyn (US). No model download is needed.
Standalone Ctrl is spoken as Control in English.

## What's new in 2.0.2

Import and preview voices with an installed language pack. Removing the pack
retains the import; reinstall the pack or change its language to use it again.

## What's new in 2.0.0

- Ten downloadable languages add 58 voices. The original five remain built in.
- Download or remove several packs together, or use **Select all**. Status
  names your downloads, and installed packs appear first when you open the list.
- Previous and Next announce the destination language or voice and wrap.

Version 1.0.2 reads UK currency in English using pounds and pence, including
"one penny." Keep another working speech engine available while testing
Phonon with TalkBack.

Version 1.0.4 lets you preview a voice before importing, correct its language
later, and opt in to playing a sample when the selected voice changes.

Version 1.0.5 supports TalkBack before the first unlock after a reboot. Open
Phonon once after updating and let it prepare the built-in voices. An imported
system voice stays private until unlock; Phonon uses a built-in voice of the
same language while the phone is still locked.

Version 1.0.6 adds optional word highlighting in compatible reading apps.

## Downloadable languages

Open **Manage languages** to see each pack's size. Select individual languages
or use **Select all**, then choose **Download selected** or **Remove selected**.
Phonon announces completed downloads. Downloads continue when the
dialog closes while the app is running. Reopen it to check progress, cancel,
or remove installed packs. The five bundled languages remain available
offline and cannot be removed. Downloaded voices also speak offline. If a
downloaded system voice is unavailable before the first unlock or is removed,
Phonon uses a bundled voice.

Optional packs: Arabic, Dutch, Finnish, Hindi, Italian, Japanese, Korean,
Norwegian Bokmal, Polish and Swedish.

## Imported voices

Version 1.0.7 updates the pronunciation rules and adds optional **Volume
boost** for speech and previews. Volume boost is off by default.

Open **Manage imported voices**, choose **Add voice** and pick a compatible
Phonon .safetensors file in Files. Use **Preview voice** before saving; the
sample uses English until you choose a language. Enter a name and select one of
the languages Phonon already speaks. The new voice is selected for preview;
it does not take over system speech unless you choose **Use this voice for
system speech**. Removing your selected system voice restores automatic
selection. Files remain on your phone, and deleting an import does not
delete the original file.
Choose **Change language** on an existing import to correct the language without
changing the selected system voice.

[Download Phonon for Android from GitHub Releases](https://github.com/OnjLouis/phononAndroid/releases/latest).
Install the APK on your device and follow Android's installer prompt.

Open Phonon to preview a voice or go to text-to-speech settings. To use it
with TalkBack, select Phonon as the preferred engine in those settings. In
Phonon, select a Language and Voice, then tap **Use this voice for system
speech**. Previewing other voices will not change that choice. Apps that
request a specific Phonon voice can still use that voice.

The built-in preview follows the language you choose. Changing languages keeps
the text you typed. Tap **Reset Sample** to return to the built-in text for the
current language.
Turn on **Play when voice changes** to hear a sample when you choose a voice.

**Pause length** applies to previews and system speech. Choose **Shorter** or
**Longer** to change sustained quiet gaps, or keep **Default** for the original
gap timing. This does not change punctuation or the speaking rate.

**Volume boost** is off by default. After first unlock, it can make
Phonon louder while softening loud peaks. Start with a comfortable
system volume.

To follow along word by word, enable **Word highlighting (experimental)** and
select Phonon in a reader that supports Android word highlighting. Use normal
speed and pitch and leave **Pause length** at **Default**. Word starts are
estimates. Phonon still reads aloud without highlighting when these settings
are changed or the reader sends a very long passage in a single request.
This setting is off by default. If you installed Phonon Preview for testing,
you can remove it after selecting the regular Phonon engine in your reader.

**Help** is in the top bar. The **About** section links to
[Gradium](https://gradium.ai/) and [Andre's software catalogue](https://onj.me/software/).

Requires a 64-bit ARM Android device with Android 9 or later. Voice setup
and speech run entirely on your device. Phonon does not send your speech text
or audio anywhere. **Check for updates** contacts GitHub and offers to download
a signed APK when an update is available.

When reporting a problem, include your phone model and Android version. For
speech delays or dropouts, mention the voice, approximate speaking rate, and
whether it happened while swiping, navigating by character, or reading a passage.

Uses [Gradium Phonon](https://gradium.ai/phonon) and the [xn-ptts runtime](https://github.com/gradium-ai/xn-ptts).
The packaged multilingual model is available for non-commercial use under
[CC BY-NC 4.0](https://creativecommons.org/licenses/by-nc/4.0/).
Model, voice catalogue, runtime and Sonic notices are included in the APK.
The Android application code is [MIT licensed](LICENSE).

The arm64 runtime is built from `xn-ptts` 0.7.0. For the shipped runtime,
apply `native/ptts-android-inline.patch` and then
`native/ptts-english-sterling.patch` and `native/ptts-android-voice-import.patch`
before building `ptts-ffi`.

For the word timing support from 1.0.6 onward, also apply
`native/ptts-android-word-timing.patch` after those three patches. This code
builds on [Christian Alfoni's xn-ptts prototype](https://github.com/christianalfoni/xn-ptts/pull/1).

Apply `native/ptts-normalization-0.8.2.patch` to backport Gradium's updated
text rules while preserving UK sterling handling, the model and the
Android word-highlighting interface.

Apply `native/ptts-android-fast-reading.patch` next. It keeps separate
prepared voice states for normal and fast reading in the same bounded cache.
Apply `native/ptts-english-reading.patch` after the existing patches for
the English reading update, followed by `native/ptts-british-english.patch`,
`native/ptts-english-cardinals.patch` and `native/ptts-english-timing-ranges.patch`.
Then apply `native/ptts-upstream-english-482.patch` followed by
`native/ptts-upstream-english-482-order.patch` for the English text rules from
[Gradium PR 482](https://github.com/gradium-ai/xn-ptts/pull/482)
(MIT OR Apache-2.0).
Then apply `native/ptts-upstream-english-487-489.patch` and
`native/ptts-desktop-notation.patch` in that order. The first combines
[Gradium PR 487](https://github.com/gradium-ai/xn-ptts/pull/487) and
[PR 489](https://github.com/gradium-ai/xn-ptts/pull/489) (MIT OR Apache-2.0)
with guards for identifiers and hyphens. The second preserves the original
text ranges for multi-word readings, including durations.
Apply `ptts-upstream-ar-fr-0.10.2.patch` after `ptts-desktop-notation.patch`.
It ports Gradium's [Arabic names](https://github.com/gradium-ai/xn-ptts/pull/500)
and [French readings](https://github.com/gradium-ai/xn-ptts/pull/508)
[updates](https://github.com/gradium-ai/xn-ptts/pull/512) from xn-ptts
0.10.2 (MIT OR Apache-2.0). Keep the existing runtime and model files.
The Arabic rule names an isolated letter but leaves marked input intact
for the screen reader's spelling prompts. Run the Arabic and French
preprocessing tests as well as the existing English and language checks.

Keep normalization inside the Rust runtime so the timing API can still
align its ranges with the caller's original text.
Link the JNI bridge with the patched runtime and Android's log library
(`-llog`). Use `-Wl,--no-undefined` to catch missing dependencies before packaging.


## Changelog

### 2.0.10

- Improves English readings of times, dates, scores, fractions, durations,
  measurements and identifiers.
- Gives slow-starting passages a small playback buffer. Short requests
  and word highlighting keep their existing timing.

### 2.0.9

- Adds a reading fallback for one installed language and announces when
  voice preparation finishes without repeating an unchanged status.
- Opens saved voice files directly from a file manager or the Share menu.
- Includes the updated English text rules and retained Arabic spelling fixes.
  The settings and Help explain how reading fallback and the preferred
  TalkBack voice differ.

Korean emoji names use Unicode CLDR 48 Korean TTS annotations and Unicode 17
emoji sequences. See the bundled phonon-unicode-license.txt for terms.

After the 2.0.12 runtime patches, apply these in order for 2.0.13: ptts-sentences-505.patch, ptts-standards-519-521.patch, ptts-android-highlight-test.patch, ptts-multilingual-notation.patch.

Apply ptts-polish-scores.patch and then ptts-appointment-dates.patch after the multilingual notation patch.

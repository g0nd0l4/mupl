# Translating /mupl/

/mupl/ uses standard Android string resources. English is the default, and Korean is maintained alongside it. Every other language can be added by anyone through a single file.

| File | Language | Status |
|---|---|---|
| `app/src/main/res/values/strings.xml` | English (default, source of truth) | Complete |
| `app/src/main/res/values-ko/strings.xml` | Korean | Complete (required) |

## Add a language

1. Create the folder `app/src/main/res/values-<code>/`, using the [Android resource qualifier](https://developer.android.com/guide/topics/resources/providing-resources#AlternativeResources) for the language:
   - language only: `values-ja`, `values-de`, `values-es`
   - language + region: `values-pt-rBR`, `values-zh-rTW`
   - script: `values-b+sr+Latn`
2. Copy `values/strings.xml` into it.
3. Delete every entry marked `translatable="false"` (for example `app_name`). The tests fail if they are left in.
4. Translate the text between the tags. Keep the `name="..."` attributes, the XML comments are only there to help.
5. Run the checks (see below), then open a pull request with just that one file.

You do not need to register the language anywhere. The build generates the list of supported languages from the `values-*` folders (`generateLocaleConfig` in `app/build.gradle.kts`), so it appears automatically in the app's **Settings → App language** list (any Android version) and, on Android 13+, in the system's **Settings → Apps → /mupl/ → Language**. Both lists come from the same folders (`supportedLocales` and `generateLocaleConfig` in `app/build.gradle.kts`).

A partial translation is fine. Any key you leave out falls back to English.

## Rules for the text

| What | Example | Rule |
|---|---|---|
| Arguments | `%1$s`, `%2$d` | Keep every argument from the English text. You may reorder them (`%2$d … %1$s`). `s` is text, `d` is a number. |
| Literal percent | `%%` | Write `%%` for a `%` sign inside a string that has arguments. |
| Apostrophe, quote | `can\'t`, `\"All\"` | Escape `'` as `\'` and `"` as `\"`. |
| `<` `>` | `vip:&lt;name&gt;` | Write them as `&lt;` and `&gt;`. |
| Plurals | `<plurals name="track_count">` | Provide the quantities your language uses (`zero`, `one`, `two`, `few`, `many`, `other`, see the [CLDR plural rules](https://www.unicode.org/cldr/charts/latest/supplemental/language_plural_rules.html)). `other` is always required. Languages without plural forms (Korean, Japanese, Chinese) use only `other`. |
| UI labels referenced in other strings | `"Add to playlist"` inside `playlists_empty` | Use the same wording as your translation of that label. |

## Checks

```powershell
cd android
.\gradlew.bat testDebugUnitTest
```

`StringResourcesTest` reads every `values-*/strings.xml` and fails if a translation:
- uses a key that does not exist in English,
- translates a `translatable="false"` key,
- has different format arguments from English (`%1$s` vs `%1$d`, a missing `%2$d`, …),
- has a `<plurals>` without `other`.

It also requires the languages listed in `REQUIRED_COMPLETE` (currently Korean) to be complete. Android lint (`gradlew lint`) reports missing translations only as warnings.

To see your translation, build and install the app (see [README](README.md#build)), then change the app or system language.

## Not translated

- Thread titles, file names, and VIP track names come from 4chan and VIP as they are.
- The music keyword chips (soundtrack, feels, gondola, …) are /wsg/ terms and match English thread titles, so they stay in English (`catalog/Keywords.kt`).
- The app name `/mupl/`.

## For developers adding strings

- Put every user-visible text in `values/strings.xml` (English) and add the Korean text to `values-ko/strings.xml` in the same change. The tests fail if Korean is missing a key.
- In Compose, use `stringResource(R.string.x)` / `pluralStringResource(R.plurals.x, n, n)`.
- Code outside the UI (sources, saver, backup) has no Context. It returns `UiText` (`org.mupl.app.i18n.UiText`) or throws `LocalizedException`, and the UI resolves the text when it is shown.
- Add a comment above a string when its arguments or context are not obvious.

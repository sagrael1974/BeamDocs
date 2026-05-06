# BeamDocs Agent Notes

Before making product or code decisions in this repo, read:

- `BeamDocs_Project_Memory.md`

That file contains the current project context, product direction, recent decisions,
important screens, Free vs Pro behavior, Smart Organization rules, localization notes,
and verification commands.

## Working Style

- Continue project discussion with the user in Polish unless they explicitly ask for another language.
- The user may test the app in German; do not assume German UI text means the conversation language should change.
- Prefer small, focused Android/Compose changes that match the existing code style.
- Do not tie app behavior to localized UI strings. Use stable keys and IDs for data/model decisions.
- After meaningful Android changes, run:

```powershell
$env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk"; $env:ANDROID_SDK_ROOT=$env:ANDROID_HOME; .\gradlew.bat :app:compileDebugKotlin --console=plain
```

When logic changes or tests are affected, also run:

```powershell
$env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk"; $env:ANDROID_SDK_ROOT=$env:ANDROID_HOME; .\gradlew.bat :app:testDebugUnitTest --console=plain
```


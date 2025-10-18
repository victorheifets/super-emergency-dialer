# Code Style and Conventions

## EditorConfig Settings
- **Indentation**: 4 spaces (not tabs)
- **Line Endings**: LF (Unix-style)
- **Charset**: UTF-8
- **Final Newline**: Always insert
- **Max Line Length**: 160 characters
- **Continuation Indent**: 4 spaces

## Kotlin Specific
- **Import Style**: Star imports after 5 items for classes and members
- **Naming Convention**: camelCase for functions and variables
- **Composable Functions**: Special naming rules (can start with capital letter)

## Detekt Rules

### Complexity
- **Long Parameter List**: Max 10 for functions, 8 for constructors (ignores default params)
- **Long Method**: Max 120 lines (ignores @Composable and @Preview)

### Style
- **Magic Numbers**: Allowed: -1, 0, 1, 2, 42, 1000 (ignores enums and @Composable)
- **Max Line Length**: 120 characters (excludes package and import statements)

### Naming
- **Function Naming**: Pattern [a-z][A-Za-z0-9]* (ignores @Composable and @Preview)

## Code Organization

### Package Structure
```
org.superemergency.dialer/
├── activities/          # Activities (MainActivity, CallActivity, etc.)
├── fragments/           # Fragments (ContactsFragment, RecentsFragment, etc.)
├── adapters/            # RecyclerView adapters
├── dialogs/             # Custom dialogs
├── emergency/           # Emergency functionality (EmergencyManager)
├── security/            # Security features (SecurityManager, validators)
├── services/            # Android services (CallService, LocationService)
├── helpers/             # Helper classes (Config, CallManager, etc.)
├── models/              # Data models
├── extensions/          # Kotlin extensions
├── receivers/           # Broadcast receivers
├── permissions/         # Permission management
├── widgets/             # Home screen widgets
├── tiles/               # Quick settings tiles
└── interfaces/          # Interfaces and listeners
```

## Kotlin Best Practices
- Use data classes for models
- Prefer extension functions over utility classes
- Use sealed classes for state management
- Companion objects for constants and factory methods
- Nullable types with safe calls (?.) instead of !!
- Use lateinit for properties initialized in onCreate/onCreateView

## Testing Conventions
- Test files mirror main source structure
- Unit tests in `app/src/test/kotlin/`
- Instrumented tests in `app/src/androidTest/kotlin/`
- Test class naming: `ClassNameTest.kt`
- Test method naming: descriptive with backticks when needed

## Documentation
- KDoc for public APIs
- Inline comments for complex logic
- TODO comments for future improvements
- TAG constants for logging

## Version Control
- Follow conventional commits when possible
- Atomic commits (one logical change per commit)
- Clear commit messages explaining why, not what

# PersonalLibraryApplication - Book Nook

## Project Summary: BookNookV2
Project Overview
BookNook is a comprehensive mobile library management application designed for book enthusiasts to catalog, organize, and secure their personal collections. The app leverages modern Android development practices, including MVVM architecture, hardware-level security, and external API integrations, to provide a seamless user experience for managing physical and digital libraries.

## Key Changes Since Week 4
Since the initial prototype, the application has undergone significant structural and functional enhancements:
•	Database Refactoring: Transitioned from basic persistence to a relational Room SQLite database, implementing foreign key constraints between Users, Books, and Bookcases.
•	Advanced Query Logic: Implemented a complex LEFT JOIN search engine, allowing users to filter their collection not only by title and author but by specific "Shelf" or "Bookcase" names.
•	Architecture Update: Fully migrated to MVVM (Model-View-ViewModel) with LiveData and Coroutines to ensure thread safety and real-time UI updates.
•	Enhanced Connectivity: Established a robust navigation flow between the Authentication (Login/Register), Dashboard (Main), and Library (Summary/Search) activities.

## Security Measures
Security was a primary focus for this release, moving beyond basic password requirements to protect user data:
•	Password hashing: passwords are stored as salted PBKDF2 hashes (HMAC-SHA256, 210,000 iterations; HMAC-SHA1 on Android 7). Accounts from older builds are upgraded on their next login. See `PasswordHasher.kt`.
•	Biometric login: the Android BiometricPrompt (strong biometrics only) unlocks the account that last logged in with a password on this device. The button is hidden when the device has no strong biometrics, and it opens nothing until the account is loaded. It is a convenience unlock and is not tied to a Keystore key. See `LoginActivity.kt`.
•	Sessions: only the logged-in user's numeric id is kept, in private SharedPreferences (not encrypted), so the session survives Android closing the app. See `UserSession.kt`.
•	Backups: the database (with password hashes) and the session file are excluded from cloud backup and device transfer. See `res/xml/backup_rules.xml` and `res/xml/data_extraction_rules.xml`.
•	Registration checks: usernames (3 to 30 letters, numbers, dots, dashes or underscores), email format and a minimum password length of 8; duplicate usernames and emails show a message instead of crashing. See `RegistrationValidator.kt` and `RegisterViewModel.kt`.

## Cosmetic & UI Improvements
•	Dynamic Dashboard: Redesigned the main landing page to include "Quick Stats" that update in real-time as users add or remove books.
•	Material Design Integration: Implemented custom styling, button behaviors (including selectableItemBackgroundBorderless), and specialized ImageButtons for a modern, professional look.
•	Responsive Layouts: Utilized ConstraintLayout throughout all activities to ensure UI consistency across various screen sizes and orientations.

## Project Demonstration
A professional walkthrough of the code and features is available below:
•	Demo Video: Watch the BookNookV2 Demonstration
## Technical Skills Learned
•	Android Development: Kotlin, XML layouts with ViewBinding, Activity Lifecycle Management.
•	Data Science: Relational SQLite mapping, Room DAO patterns, and SQL Joins.
•	Security: Biometric API integration and secure data persistence.
•	Tooling: Git/GitHub for version control and ML Kit for barcode vision.

---

Links

GitHub Repository: https://github.com/WattsOfCode/PersonalLibraryApplication

Video link: https://youtu.be/6Q5-MfEQdis

---

## Installation

```bash
# Clone the repository
git clone https://github.com/WattsOfCode/PersonalLibraryApplication.git

# Open to the project folder
Launch Android Studio and select Open, then choose AndroidStudioProjects/CPBookNookV2 (the module lives there, not at the repo root).

# Sync Gradle
Allow Android Studio to download the necessary dependencies (Gradle will do this automatically).

# Start the application
Connect an Android device via USB or start an Emulator and click the 'Run' (Green Play button) in Android Studio.

## Requirements
- JDK 17, Android Studio with Android Gradle Plugin 9.0.1 (Gradle 9.2.1 wrapper)
- compileSdk 36, minSdk 24

## Book lookup (free)
Scanning looks a book up in Google Books first and fills any blank fields (description, genre, pages, cover) from Open Library. Results are cached on the device, so each book is fetched once. Both services are free. To raise Google's shared daily quota, create a free Google Books API key in a Google Cloud project with no billing account and add it to `AndroidStudioProjects/CPBookNookV2/local.properties` (not committed):

```
GOOGLE_BOOKS_API_KEY=your-key-here
```

## Tests
```bash
cd AndroidStudioProjects/CPBookNookV2
./gradlew testDebugUnitTest
```

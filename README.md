# home-manager

An app to manage a household: staff, expenses, assets, maintenance and more, across one or more properties. Web app built with Expo; native iPhone and iPad (SwiftUI) and Android (Jetpack Compose) apps share its data contract.

- [Feature plan](docs/FEATURES.md)
- [Design system](docs/DESIGN.md)
- [Data model and sync](docs/DATA_MODEL.md)
- [Connect Supabase](docs/SUPABASE_SETUP.md)
- [Style mockup](docs/design/style-mockup.html) (open in a browser)

Status: every planned feature works in the web app on sample data. Connect your Supabase project with [docs/SUPABASE_SETUP.md](docs/SUPABASE_SETUP.md). Native apps: [`native/ios`](native/ios) (SwiftUI) and [`native/android`](native/android) (Jetpack Compose).

## Run it

```bash
npm install
npx expo start --web
```

Build a single-file web preview:

```bash
npm run build:preview
```

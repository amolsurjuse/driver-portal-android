# ElectraHub Driver Portal Android

Native Android driver portal for ElectraHub, built to mirror the iOS driver portal feature set and backend contracts.

## Feature Parity

- Auth shell with login and session state.
- Charger discovery with station and connector cards.
- Charging start/stop using `/session/api/v1/sessions/start` and `/stop`.
- Active charging dashboard with SSE stream support.
- Simulator access panel on the active charging screen, including charger link and 4-digit security code.
- Payments and receipt breakdown with idle fee and subscription discount fields.
- Dashboard, history, subscriptions, notifications, Sparky chat, profile, and terms screens.

## Backend Contract

The app uses the same base host pattern as iOS:

- `https://api.electrahub.net/auth`
- `https://api.electrahub.net/payment`
- `https://api.electrahub.net/user`
- `https://api.electrahub.net/station`
- `https://api.electrahub.net/charger`
- `https://api.electrahub.net/session`
- `https://api.electrahub.net/subscription`
- `https://api.electrahub.net/notification`
- `https://api.electrahub.net/ai`

Override `API_BASE_HOST` in `app/build.gradle.kts` per environment or CI flavor.

## Build

This repository expects Android Studio or a CI agent with Android SDK and Gradle available.

```powershell
gradle assembleDebug
```

This workstation did not have Gradle or Android SDK configured when the project was scaffolded.

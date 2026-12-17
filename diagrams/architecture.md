# Architecture – Reliability QA (NFR-01 – NFR-07)

This diagram shows how the application supports the Reliability QA: the main components and
how they interact when a change is saved online, saved offline, and synced later.

```mermaid
flowchart TD
    User([User]) -- "1 · saves a change" --> UI

    subgraph App[Android app]
        UI["UI – Compose screens<br/>OfflineBanner: offline, last synced,<br/>'N changes waiting to sync' (NFR-03, 04)<br/>Snackbar: saved / will retry (NFR-05, 06)"]
        VM["AppViewModel – single source of truth"]
        Tracker["SyncTracker<br/>counts unconfirmed changes (NFR-04, 07)"]
        Net["NetworkMonitor<br/>real connection"]
        SDK[("Firestore SDK<br/>local copy + write queue (NFR-01, 03)")]
    end

    Server[("Cloud Firestore")]

    UI -- "2 · user action" --> VM
    VM -- "3 · write" --> SDK
    VM -- "4 · track until confirmed" --> Tracker
    SDK -- "5 · send, retry when online" --> Server
    SDK -- "6 · confirmed / refused" --> VM
    VM -- "7 · state and feedback" --> UI
    Net -- "online / offline" --> VM
```

## Main components

| Component | File | Responsibility | NFR |
|---|---|---|---|
| UI – Compose screens | `ui/<feature>/` | Show data and the amber `OfflineBanner`: network error, automatic retry and last synced time. | 03, 04 |
| Navigation – `AppNavHost` | `navigation/AppNavHost.kt` | Moves between screens independently of requests; hosts the snackbar and starts `NetworkMonitor`. | 02, 05, 06 |
| `AppViewModel` | `data/AppViewModel.kt` | Single state holder. Applies each change locally, writes it to Firestore and reports the result. | 02, 03 |
| Firestore SDK | library | Keeps a local copy of the data, queues writes and retries them automatically. | 01, 03 |
| `SyncTracker` | `data/SyncTracker.kt` | Counts changes the server hasn't confirmed and knows which ones waited for the connection. | 04, 07 |
| `NetworkMonitor` | `data/NetworkMonitor.kt` | Watches the device's real connection (Wi-Fi, mobile data, airplane mode). | 03 |

## Flow of one change

1. The user saves a change (e.g. an expense), and the screen calls `AppViewModel`.
2. `AppViewModel` applies it locally at once and writes it to Firestore, so the app keeps working
   (NFR-02, 03). `SyncTracker` counts it until the server confirms it.
3. **Online:** Firestore sends it right away → snackbar "Expense saved" (NFR-05).
4. **Offline:** Firestore keeps it on the device → snackbar "will retry automatically" (NFR-06),
   and the banner shows "1 change waiting to sync" (NFR-04).
5. When the connection returns, Firestore sends the waiting changes by itself (NFR-01).
6. Once nothing is waiting, a "Sync succeeded" notification and a snackbar appear (NFR-07).

Log in and sign up can't be queued by Firestore. If the user taps the button offline, the screen
keeps the request and sends it when the connection returns, as long as the screen stays open.

If the server refuses a change, a snackbar shows an error and it is not reported as synced.

## Limitations

- The "waiting to sync" count is kept in memory. If the app is fully closed while offline, Firestore
  still sends the changes later, but the count and the "Sync succeeded" notification are lost.
- "Online" means the device has a network connection, not that the server is reachable.
- "Saved" is shown when a change is made online, before the server has confirmed it.
- Payment screens (21–23) have no offline banner, as the navigation model excludes them from
  error-handling additions.

Tests: `app/src/test/java/com/example/myapplication/data/SyncTrackerTest.kt`.

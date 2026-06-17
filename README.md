# Etherfi — Transaction Signing Flow

A Transaction Signing Flow for Android that can be triggered from multiple screens, displays a shared signing UI, and returns the signature to the originating flow. Built with MVI, Hilt, Jetpack Compose, and coroutines.

## Quick Start

### Prerequisites

- Android Studio Ladybug or later (AGP 9.0.1)
- JDK 17 (bundled with Android Studio)
- Android SDK with API 36

### Build & Run

```bash
# Set JAVA_HOME to Android Studio's bundled JDK
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"

# Build
./gradlew assembleDebug

# Run tests
./gradlew test

# Static analysis
./gradlew detekt ktlintCheck lint
```

Install the debug APK on an emulator or device running API 29+.

### Wallet Bonus (Reown Integration)

The wallet signing infrastructure is fully built behind a `WalletRepository` interface. To connect the real Reown SDK:

1. Create a project at [Reown Dashboard](https://cloud.reown.com/) to get a `projectId`
2. Add the `projectId` to `local.properties` (never committed):
   ```
   reown.projectId=YOUR_PROJECT_ID
   ```
3. Pin the `com.reown:android-bom` version from [Maven Central](https://central.sonatype.com/search?q=com.reown) in `libs.versions.toml`
4. Replace `StubWalletRepository` with a real implementation that initializes AppKit and bridges its delegate callbacks into coroutines/Flow
5. No changes needed to the signing feature, consumers, or coordinator

Currently, a `StubWalletRepository` simulates connection and signing with realistic delays.

## Package Map

```
com.jarval.etherfi/
├── core/signing/              # Contracts only — zero Android/Compose imports
│   ├── SigningCoordinator.kt  #   The suspend-based coordination interface
│   ├── Signer.kt              #   Strategy interface for signing methods
│   └── model/                 #   SigningRequest, SigningResult, SignMethod, etc.
│
├── signing/                   # Reusable signing FEATURE
│   ├── SigningState/Intent/Processor/ViewModel/Screen
│   ├── internal/              #   DefaultSigningCoordinator implementation
│   ├── navigation/            #   Type-safe NavGraphBuilder extension
│   └── signers/               #   MockSigner, PasskeySigner, OtpSigner, EoaSigner
│
├── data/                      # Shared data layer
│   ├── TransactionQuotation.kt
│   ├── QuotationRepository.kt / MockQuotationRepository.kt
│   └── TransactionRepository.kt / MockTransactionRepository.kt
│
├── views/
│   ├── withdrawal/            # Consumer: withdrawal flow
│   │   └── WithdrawalState/Intent/Processor/ViewModel/Screen
│   │
│   └── transfer/              # Consumer: transfer flow (proves reusability)
│       └── TransferState/Intent/Processor/ViewModel/Screen
│
├── wallet/                    # Wallet connection abstraction
│   ├── WalletRepository.kt   #   Interface for wallet connection + signing
│   ├── WalletConnectionState.kt
│   ├── WalletSignResult.kt
│   └── internal/              #   StubWalletRepository + DataStore persistence
│
├── navigation/                # @Serializable screen route objects
├── di/                        # Hilt modules
├── mvi/                       # MviViewModel base class
├── common/                    # AppResult typed error model
└── ui/theme/                  # Material 3 theme
```

## Architecture

See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) for the full explanation of the signing coordination mechanism.

**The core idea:** any processor signs with one suspend call:

```kotlin
val result = coordinator.requestSignature(SigningRequest(challenge, WITHDRAWAL))
when (result) {
    is Signed    -> submit(result.signature)
    is Cancelled -> /* return to idle */
    is Failed    -> /* surface error */
}
```

Navigation, UI, and signing method selection all happen behind that call. The processor's logic stays linear and navigation-free.

## Trade-offs

See [docs/TRADE_OFFS.md](docs/TRADE_OFFS.md) for alternatives considered (nav result via SavedStateHandle, callbacks, EventBus, Channel vs. CompletableDeferred, modularization).

## Tests

57 unit tests + 16 Compose UI tests:

| Suite | Tests | Type | What it covers |
|---|---|---|---|
| `DefaultSigningCoordinatorTest` | 9 | Unit | Happy path, cancellation variants, re-entrancy, sequential flows |
| `SigningProcessorTest` | 15 | Unit | Method selection, sign/cancel/retry, error states, wallet connect/disconnect, EOA flow |
| `EoaSignerTest` | 7 | Unit | Approve/reject/timeout/failed mapping, disconnected guard |
| `WithdrawalProcessorTest` | 12 | Unit | Full flow, cancel, failures, expiry, loading states, cancellation matrix |
| `TransferProcessorTest` | 14 | Unit | Same coverage as withdrawal, verifies `OperationType.TRANSFER` |
| `WithdrawalContentTest` | 8 | UI | Input/loading/success/error states, button enable logic, callbacks |
| `TransferContentTest` | 8 | UI | Input/loading/success/error states, dual-field validation, callbacks |

```bash
./gradlew test                       # unit tests
./gradlew connectedDebugAndroidTest  # Compose UI tests (requires emulator)
```

## Tech Stack

- **Language:** Kotlin 2.0.21
- **UI:** Jetpack Compose (BOM 2025.04.01), Material 3
- **Architecture:** MVI (custom `MviViewModel` base), Hilt 2.59.2
- **Async:** Coroutines 1.10.2, Flow, `CompletableDeferred`, `Channel`
- **Navigation:** Navigation-Compose 2.9.0, type-safe `@Serializable` routes
- **Serialization:** kotlinx-serialization 1.7.3
- **Persistence:** DataStore Preferences 1.1.7
- **Build:** AGP 9.0.1, Gradle 9.2.1, KSP 2.3.9, version catalog
- **Quality:** detekt 1.23.8, ktlint 12.2.0, Android Lint
- **Test:** JUnit 4, kotlinx-coroutines-test, Turbine 1.2.0

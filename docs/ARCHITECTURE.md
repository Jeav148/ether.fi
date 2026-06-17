# Architecture: Signing Coordination Mechanism

## The Problem

In MVI, processors own business logic as linear suspend code. A withdrawal processor needs to: fetch a quotation, present a signing UI on a **separate navigation destination**, wait for the result, then submit. The naive approach — reading a nav result in the ViewModel or passing a callback into navigation — fractures the processor's linear flow and leaks navigation concerns into business logic.

## The Solution: A Suspend-Based Coordination Seam

A singleton `SigningCoordinator` exposes a single suspend function. Any processor signs with one call:

```kotlin
val result = coordinator.requestSignature(SigningRequest(challenge, WITHDRAWAL))
when (result) {
    is Signed    -> submit(result.signature)
    is Cancelled -> // return to idle
    is Failed    -> // surface error
}
```

The processor's logic stays linear, navigation-free, and trivially testable.

## How It Works

```
┌─────────────────┐   requestSignature()   ┌─────────────────────┐
│ Consumer         │ ───────────────────►  │ SigningCoordinator   │
│ Processor        │   (suspends here)     │ (singleton)          │
│ (Withdrawal,     │                       │                      │
│  Transfer, etc.) │                       │ pending: Completable │
│                  │                       │   Deferred<Result>   │
│                  │                       │                      │
│                  │                       │ navChannel: Channel  │
│                  │   SigningResult        │   <SigningNavCommand>│
│                  │ ◄─────────────────── │                      │
└─────────────────┘   (resumes)            └──────────┬───────────┘
                                                      │
                                        Show/Dismiss  │  complete()
                                                      │
                              ┌────────────────────────┼──────────────┐
                              │                        ▼              │
                              │   ┌─────────────────────────────┐     │
                              │   │ Nav Host (MainActivity)     │     │
                              │   │ Collects navigation flow    │     │
                              │   │ lifecycle-aware (STARTED)   │     │
                              │   └─────────┬───────────────────┘     │
                              │             │ navigate / pop          │
                              │             ▼                         │
                              │   ┌─────────────────────────────┐     │
                              │   │ Signing Screen              │     │
                              │   │ ┌─────────────────────────┐ │     │
                              │   │ │ SigningProcessor         │ │     │
                              │   │ │ - selects Signer strategy│ │     │
                              │   │ │ - calls signer.sign()    │ │     │
                              │   │ │ - coordinator.complete() │─┼─────┘
                              │   │ └─────────────────────────┘ │
                              │   └─────────────────────────────┘
                              │          App-level scope
                              └───────────────────────────────────────┘
```

## Key Primitives

| Primitive | Role |
|---|---|
| `CompletableDeferred<SigningResult>` | One-shot result container. The processor `await()`s it; the signing screen `complete()`s it. |
| `Channel<SigningNavCommand>` | Decouples the coordinator from navigation. Emits `Show` / `Dismiss`; a single app-level collector in `MainActivity` translates these into `NavController` calls. |
| `synchronized` lock | Guards the `pending` deferred for thread-safe re-entrancy rejection. Chosen over coroutine `Mutex` because `complete()` is non-suspending. |
| `try/finally` with `NonCancellable` | Guarantees cleanup (clear `pending`, emit `Dismiss`) whether the call returns, throws, or is cancelled. |

## Pluggable Signing Strategies

Signing methods are `Signer` implementations (Mock, Passkey, OTP, EOA) registered via Hilt `@IntoMap`. Adding a new method means adding one class and one `@Provides` — zero edits to the signing flow. The EOA signer delegates to `WalletRepository`, which abstracts the Reown SDK behind a coroutine-friendly interface.

## Boundaries

- **`core/signing/`** — contracts only. Zero Android, Compose, or SDK imports. This is what consumers depend on.
- **`signing/`** — the reusable signing feature (UI + processor + strategies + coordinator impl). Knows about Compose and signers, never about withdrawal or transfer.
- **`views/withdrawal/`, `views/transfer/`** — consumers. Depend on `core/signing/` contracts, never on `signing/` internals.
- **`wallet/`** — wallet connection abstraction. The signing feature depends on the `WalletRepository` interface; the Reown SDK lives behind the implementation.

## Process Death

An in-memory `CompletableDeferred` does not survive process death. This is a conscious trade-off: the coordination mechanism's simplicity and testability outweigh the edge case. Mitigation: consumer ViewModels persist essential inputs (amount, recipient) in `SavedStateHandle` so the user can re-initiate the flow after restoration.

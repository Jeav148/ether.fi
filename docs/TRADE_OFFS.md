# Trade-offs: Alternatives Considered

## Primary Decision: How the Processor Waits for a Signature

The chosen design uses a `CompletableDeferred` inside a singleton `SigningCoordinator`, exposed as a single `suspend fun requestSignature()`. The processor parks at `deferred.await()`, navigation happens behind that call via a `Channel<SigningNavCommand>`, and the signing screen delivers the result via `coordinator.complete()`.

### Alternatives

| Approach | Why not chosen |
|---|---|
| **Nav result via `SavedStateHandle`** — signing screen writes a result key, originating screen reads it | Survives process death, but the result lands in the *ViewModel*, not inside the suspended processor. The processor's linear flow fractures into a re-entry/resume dance. Type-unsafe string keys create coupling. Good as a process-death fallback, poor as the primary coordination seam. |
| **Callback passed into navigation** — originating screen passes a lambda to the signing destination | Couples business logic to navigation. The callback cannot survive configuration change or process death. Difficult to unit-test because the callback's lifecycle is tied to the navigation stack. |
| **App-wide `EventBus` / global `SharedFlow` of results** — signing screen emits, originating screen collects | Works but is implicit and order-dependent. Hard to reason about which request a result belongs to when multiple consumers exist. Weak typing of the request/response pairing. Race conditions if multiple screens try to sign concurrently. |
| **`Channel(RENDEZVOUS)` instead of `CompletableDeferred`** | Viable and idiomatic. `CompletableDeferred` was chosen because the interaction is strictly one-shot (one request, one response), which it models more explicitly. A `Channel` would work equally well — this is a stylistic preference, not a strong technical argument. |
| **Full Gradle modularization** (`:core:signing-api`, `:feature:signing`, `:feature:withdrawal`) | The right long-term boundary. With two consumers already, the package structure maps 1:1 to future modules. Deferred because the overhead of multi-module Gradle configuration adds complexity without changing the dependency graph for this scope. Documented as a deliberate, scoped trade-off, not an oversight. |

## Secondary Decisions

### Re-entrancy: reject vs. queue

A second `requestSignature()` while one is pending returns `Failed(AlreadyInProgress)` immediately rather than queuing. Queuing adds complexity (queue management, ordering guarantees, potential memory leaks) for a scenario that shouldn't happen in normal app flow. The reject-with-typed-error approach surfaces the issue clearly and lets the caller decide how to handle it.

### `synchronized` vs. coroutine `Mutex`

The coordinator uses `synchronized` to guard the `pending` field. `Mutex` would be the coroutine-idiomatic choice, but `complete()` is called from a non-suspending context (the signing processor's `coordinator.complete(result)` call). Since `synchronized` only guards a field swap (not a long-held lock), it avoids the need to make `complete()` a suspend function while remaining thread-safe.

### Stub wallet implementation vs. real Reown SDK

The `WalletRepository` interface abstracts the wallet entirely. The current `StubWalletRepository` simulates connection and signing with delays. The real Reown implementation would:
- Initialize AppKit in `Application.onCreate()` with app metadata and `eip155` chains
- Wrap `AppKit.ModalDelegate` callbacks into a `callbackFlow` for reactive state
- Bridge the async session-request response into `suspendCancellableCoroutine`

This was deferred because the Reown `projectId` (from the Dashboard) and `com.reown:android-bom` version (from Maven Central) must be human-supplied. The architecture is ready — swapping the implementation requires no changes to the signing feature or any consumer.

### Process death: acknowledge vs. solve

The `CompletableDeferred` is in-memory and does not survive process death. Rather than adding a complex `SavedStateHandle`-based result bus (which would fracture the processor's linear flow — the very problem this architecture solves), we mitigate by persisting consumer inputs in `SavedStateHandle`. After process restoration, the user re-taps "Continue" and the flow restarts from the quotation fetch. This is an honest trade-off: the signing coordination is clean and testable at the cost of not resuming mid-signing after process death.

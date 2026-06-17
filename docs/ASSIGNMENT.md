# Android SE Home Assignment

## Overview

Build a Transaction Signing Flow that can be triggered from multiple screens, displays a shared signing UI, and returns the signature to the originating flow.

## Background

Our app requires users to sign certain operations (withdrawals, transfers, swaps) using authentication. The flow works as follows:

1. User initiates an operation (e.g., withdrawal)
2. Backend returns a quotation containing a "challenge" string that must be signed
3. App presents a shared signing UI
4. User completes authentication
5. Signing UI returns the signature to the originating screen
6. Originating screen submits the signed transaction

## The Challenge

The complexity lies in MVI architecture:

- Processors handle business logic and repository calls
- Processors need to trigger the signing UI mid-flow
- The processor/screen must suspend and wait for the signing result
- Once the signature is received, the flow continues to submit the transaction

## Data Models

```kotlin
data class TransactionQuotation(
    val id: String,
    val amount: String,
    val fee: String,
    val challenge: String,
    val expiresAt: Long,
)

enum class OperationType {
    WITHDRAWAL,
    TRANSFER,
    SWAP,
}

data class SigningRequest(
    val challenge: String,
    val operationType: OperationType,
)
```

## Signing UI Screen

Create a signing screen that:

- Displays the operation type and a "Sign" options buttons (mock options: Passkeys, OTP, EOA)
- Simulates signing delay (1-2 seconds)
- Returns SigningResult to the caller
- Handles cancellation (back button)

Note: You don't need to implement actual passkey/sign — just simulate the signing with a delay and return a mock signature.

## Triggering Screen (Withdrawal Example)

Create a WithdrawalScreen that demonstrates the flow:

1. User enters amount and taps "Continue"
2. Processor fetches quotation (mock this)
3. When quotation is received, trigger the signing UI
4. Wait for signing result
5. On success: submit signed transaction (mock this), show success
6. On cancel/error: return to withdrawal screen with appropriate state

## Integration Requirements

- The signing flow must be reusable from any screen/processor
- Follow the MVI patterns (processors, intents, state)
- Use Hilt for dependency injection

## Deliverables

1. Source code — Implement in new feature packages: `views/withdrawal/`, `signing/`, (bonus) `wallet/`
2. Architecture document (1 page max) — Explain your approach for the signing coordination mechanism
3. Trade-offs — Briefly describe alternatives you considered and why you chose your approach

## Evaluation Criteria

- **Architecture (40%):** Clean separation of concerns, proper MVI, reusability, how the processor "waits" for signing result
- **Kotlin/Coroutines (25%):** Proper use of Flows/Channels, lifecycle awareness, cancellation handling
- **Code Quality (20%):** Readability and naming, error handling, following codebase conventions
- **UI/UX (15%):** Basic Compose implementation, loading/error states, proper navigation handling

## Bonus — Reown Wallet Integration

Integrate Reown to add EOA wallet signing as an option:

1. Wallet Connection — Add "Connect Wallet" option, implement Reown AppKit, display address, handle disconnect
2. EOA Signing — When connected, use wallet to sign the challenge, return signature in SigningResult
3. Signing Method Selection — User chooses Mock Sign or Wallet Sign; if not connected, prompt connection first
4. State Management — Persist connection across sessions, handle disconnection gracefully

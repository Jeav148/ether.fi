package com.jarval.etherfi.signing.internal

import app.cash.turbine.test
import com.jarval.etherfi.core.signing.model.OperationType
import com.jarval.etherfi.core.signing.model.SignMethod
import com.jarval.etherfi.core.signing.model.SigningError
import com.jarval.etherfi.core.signing.model.SigningNavCommand
import com.jarval.etherfi.core.signing.model.SigningRequest
import com.jarval.etherfi.core.signing.model.SigningResult
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class DefaultSigningCoordinatorTest {

    private lateinit var coordinator: DefaultSigningCoordinator

    private val request = SigningRequest(
        challenge = "test-challenge-abc123",
        operationType = OperationType.WITHDRAWAL,
    )

    @Before
    fun setUp() {
        coordinator = DefaultSigningCoordinator()
    }

    @Test
    fun `requestSignature returns Signed when complete is called with Signed`() = runTest {
        coordinator.navigation.test {
            val result = async { coordinator.requestSignature(request) }

            // Nav host should see Show
            assertEquals(SigningNavCommand.Show(request), awaitItem())

            // Signing screen delivers success
            val expected = SigningResult.Signed("sig-0xABC", SignMethod.MOCK)
            coordinator.complete(expected)

            // Processor resumes with the result
            assertEquals(expected, result.await())

            // Nav host should see Dismiss
            assertEquals(SigningNavCommand.Dismiss, awaitItem())

            cancelAndConsumeRemainingEvents()
        }
    }

    @Test
    fun `requestSignature returns Cancelled when complete is called with Cancelled`() = runTest {
        coordinator.navigation.test {
            val result = async { coordinator.requestSignature(request) }

            assertEquals(SigningNavCommand.Show(request), awaitItem())

            coordinator.complete(SigningResult.Cancelled)

            assertSame(SigningResult.Cancelled, result.await())
            assertEquals(SigningNavCommand.Dismiss, awaitItem())

            cancelAndConsumeRemainingEvents()
        }
    }

    @Test
    fun `requestSignature returns Failed when complete is called with Failed`() = runTest {
        coordinator.navigation.test {
            val result = async { coordinator.requestSignature(request) }

            assertEquals(SigningNavCommand.Show(request), awaitItem())

            val expected = SigningResult.Failed(SigningError.Timeout)
            coordinator.complete(expected)

            assertEquals(expected, result.await())
            assertEquals(SigningNavCommand.Dismiss, awaitItem())

            cancelAndConsumeRemainingEvents()
        }
    }

    @Test
    fun `cancelling caller scope emits Dismiss and clears pending state`() = runTest {
        coordinator.navigation.test {
            // Launch requestSignature in a child scope we can cancel independently
            val callerJob = launch {
                coordinator.requestSignature(request)
            }

            assertEquals(SigningNavCommand.Show(request), awaitItem())

            // Simulate the originating screen leaving scope
            callerJob.cancel()

            // The finally block should still emit Dismiss
            assertEquals(SigningNavCommand.Dismiss, awaitItem())

            // Pending state should be cleared — a new request should succeed, not get AlreadyInProgress
            val secondResult = async { coordinator.requestSignature(request) }
            assertEquals(SigningNavCommand.Show(request), awaitItem())

            coordinator.complete(SigningResult.Signed("sig-after-cancel", SignMethod.MOCK))
            val result = secondResult.await()
            assertTrue(result is SigningResult.Signed)

            assertEquals(SigningNavCommand.Dismiss, awaitItem())

            cancelAndConsumeRemainingEvents()
        }
    }

    @Test
    fun `second concurrent request returns Failed AlreadyInProgress`() = runTest {
        coordinator.navigation.test {
            // First request — parks on await
            val first = async { coordinator.requestSignature(request) }
            assertEquals(SigningNavCommand.Show(request), awaitItem())

            // Second request while first is pending
            val secondRequest = SigningRequest("other-challenge", OperationType.TRANSFER)
            val second = async { coordinator.requestSignature(secondRequest) }

            // Second should fail immediately
            val secondResult = second.await()
            assertEquals(
                SigningResult.Failed(SigningError.AlreadyInProgress),
                secondResult,
            )

            // First should still be pending and completable
            coordinator.complete(SigningResult.Signed("first-sig", SignMethod.OTP))
            assertEquals(
                SigningResult.Signed("first-sig", SignMethod.OTP),
                first.await(),
            )

            assertEquals(SigningNavCommand.Dismiss, awaitItem())

            cancelAndConsumeRemainingEvents()
        }
    }

    @Test
    fun `complete with no pending request is a no-op`() = runTest {
        // Should not throw
        coordinator.complete(SigningResult.Signed("orphan", SignMethod.MOCK))
        coordinator.complete(SigningResult.Cancelled)
    }

    @Test
    fun `complete after caller scope is cancelled is a safe no-op`() = runTest {
        coordinator.navigation.test {
            val callerJob = launch {
                coordinator.requestSignature(request)
            }

            assertEquals(SigningNavCommand.Show(request), awaitItem())
            callerJob.cancel()
            assertEquals(SigningNavCommand.Dismiss, awaitItem())

            // Late complete after cancellation — must not throw or leak
            coordinator.complete(SigningResult.Signed("late-sig", SignMethod.MOCK))
            coordinator.complete(SigningResult.Cancelled)

            cancelAndConsumeRemainingEvents()
        }
    }

    @Test
    fun `back press via complete Cancelled while signing is pending`() = runTest {
        coordinator.navigation.test {
            val result = async { coordinator.requestSignature(request) }
            assertEquals(SigningNavCommand.Show(request), awaitItem())

            // Simulate back press on signing screen
            coordinator.complete(SigningResult.Cancelled)

            assertSame(SigningResult.Cancelled, result.await())
            assertEquals(SigningNavCommand.Dismiss, awaitItem())

            // Coordinator is clean — next request works
            val next = async { coordinator.requestSignature(request) }
            assertEquals(SigningNavCommand.Show(request), awaitItem())
            coordinator.complete(SigningResult.Signed("next-sig", SignMethod.MOCK))
            assertTrue(next.await() is SigningResult.Signed)
            assertEquals(SigningNavCommand.Dismiss, awaitItem())

            cancelAndConsumeRemainingEvents()
        }
    }

    @Test
    fun `sequential request-complete cycles work independently`() = runTest {
        coordinator.navigation.test {
            // First cycle
            val first = async { coordinator.requestSignature(request) }
            assertEquals(SigningNavCommand.Show(request), awaitItem())
            coordinator.complete(SigningResult.Signed("sig-1", SignMethod.MOCK))
            assertEquals(SigningResult.Signed("sig-1", SignMethod.MOCK), first.await())
            assertEquals(SigningNavCommand.Dismiss, awaitItem())

            // Second cycle — fresh state
            val secondRequest = SigningRequest("challenge-2", OperationType.SWAP)
            val second = async { coordinator.requestSignature(secondRequest) }
            assertEquals(SigningNavCommand.Show(secondRequest), awaitItem())
            coordinator.complete(SigningResult.Cancelled)
            assertSame(SigningResult.Cancelled, second.await())
            assertEquals(SigningNavCommand.Dismiss, awaitItem())

            cancelAndConsumeRemainingEvents()
        }
    }
}

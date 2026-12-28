package locker.features.card.application;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicLong;

class PinSessionLeaseTest {
    @Test
    void deadlineIsMonotonicAndSnapshotPollingDoesNotExtendIt() {
        var time = new AtomicLong();
        var lease = new PinSessionLease(time::get);
        assertNull(lease.snapshot());
        lease.start();
        String first = (String) lease.snapshot().get("id");
        time.set(119_999_000_000L);
        assertEquals(1L, lease.snapshot().get("remainingMs"));
        assertTrue(lease.matches(first));
        time.set(120_000_000_000L);
        assertTrue(lease.expired());
        lease.touch();
        assertFalse(lease.active());
        assertFalse(lease.matches(first));
        lease.start();
        assertNotEquals(first, lease.snapshot().get("id"));
        lease.clear();
        assertFalse(lease.active());
        assertNull(lease.snapshot());
    }

    @Test
    void actualActivityRenewsDeadlineButOldBindingsCannotMatchNewSessions() {
        var time = new AtomicLong();
        var lease = new PinSessionLease(time::get);
        lease.configure(2);
        lease.start();
        String first = (String) lease.snapshot().get("id");
        time.set(1_900_000_000L);
        lease.touch();
        time.set(3_000_000_000L);
        assertTrue(lease.active());
        time.set(3_900_000_000L);
        assertTrue(lease.expired());
        lease.start();
        assertFalse(lease.matches(first));
        assertThrows(IllegalArgumentException.class, () -> lease.configure(0));
        assertThrows(IllegalArgumentException.class, () -> lease.configure(3601));
    }
}

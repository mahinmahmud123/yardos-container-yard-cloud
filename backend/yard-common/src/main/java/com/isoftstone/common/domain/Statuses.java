package com.isoftstone.common.domain;

import java.util.Set;

/**
 * Central vocabulary for yard state machines. Keeping status strings in one
 * place prevents drift between services and the front end.
 */
public final class Statuses {

    private Statuses() {
    }

    public static final class Container {
        public static final String IN_YARD = "IN_YARD";
        public static final String RESERVED = "RESERVED";
        public static final String DISPATCHED = "DISPATCHED";
        public static final String MAINTENANCE = "MAINTENANCE";

        public static final Set<String> ALL = Set.of(IN_YARD, RESERVED, DISPATCHED, MAINTENANCE);

        public static Set<String> targetsOf(String current) {
            return switch (current) {
                case IN_YARD -> Set.of(RESERVED, DISPATCHED, MAINTENANCE);
                case RESERVED -> Set.of(IN_YARD, DISPATCHED, MAINTENANCE);
                case DISPATCHED -> Set.of(IN_YARD);
                case MAINTENANCE -> Set.of(IN_YARD);
                default -> Set.of();
            };
        }
    }

    public static final class Driver {
        public static final String AVAILABLE = "AVAILABLE";
        public static final String ON_TRIP = "ON_TRIP";
        public static final String OFF_DUTY = "OFF_DUTY";
        public static final String SUSPENDED = "SUSPENDED";

        public static final Set<String> ALL = Set.of(AVAILABLE, ON_TRIP, OFF_DUTY, SUSPENDED);
    }

    public static final class Billing {
        public static final String PENDING = "PENDING";
        public static final String PAID = "PAID";
        public static final String VOID = "VOID";

        public static final Set<String> ALL = Set.of(PENDING, PAID, VOID);
    }

    public static final class Customs {
        public static final String CLEARED = "CLEARED";
        public static final String HOLD = "HOLD";
        public static final String INSPECTION = "INSPECTION";

        public static final Set<String> ALL = Set.of(CLEARED, HOLD, INSPECTION);
    }

    public static final class Order {
        public static final String CONFIRMED = "CONFIRMED";
        public static final String COMPLETED = "COMPLETED";
        public static final String CANCELLED = "CANCELLED";

        public static final Set<String> ALL = Set.of(CONFIRMED, COMPLETED, CANCELLED);
    }
}

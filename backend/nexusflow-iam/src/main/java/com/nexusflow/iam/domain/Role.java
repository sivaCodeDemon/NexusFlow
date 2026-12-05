package com.nexusflow.iam.domain;

import jakarta.persistence.*;

import java.util.UUID;

/**
 * Fixed reference data (7 rows, seeded by Flyway V2). Never created or
 * deleted by application code.
 */
@Entity
@Table(name = "roles")
public class Role {

    @Id
    private UUID id;

    @Column(nullable = false, unique = true, length = 60)
    private String name;

    @Column(length = 500)
    private String description;

    protected Role() {}

    public Role(UUID id, String name, String description) {
        this.id = id;
        this.name = name;
        this.description = description;
    }

    /** The seven platform roles, keyed by their seeded ids. */
    public static final class Seed {
        public static final UUID PLATFORM_ADMIN = UUID.fromString("00000000-0000-0000-0000-000000000001");
        public static final UUID ORG_ADMIN = UUID.fromString("00000000-0000-0000-0000-000000000002");
        public static final UUID BC_MANAGER = UUID.fromString("00000000-0000-0000-0000-000000000003");
        public static final UUID INCIDENT_MANAGER = UUID.fromString("00000000-0000-0000-0000-000000000004");
        public static final UUID OPERATIONS_ENGINEER = UUID.fromString("00000000-0000-0000-0000-000000000005");
        public static final UUID AUDITOR = UUID.fromString("00000000-0000-0000-0000-000000000006");
        public static final UUID READ_ONLY = UUID.fromString("00000000-0000-0000-0000-000000000007");

        private Seed() {}
    }

    public UUID getId() { return id; }
    public String getName() { return name; }
    public String getDescription() { return description; }
}

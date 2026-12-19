package com.eternivity.cricketscorer;

import ch.vorburger.exec.ManagedProcessException;
import ch.vorburger.mariadb4j.DB;
import ch.vorburger.mariadb4j.DBConfigurationBuilder;

/**
 * A throwaway MariaDB, the same engine as production. The V1 tables are created by hand, as they
 * were on the real server, so Flyway has to baseline them.
 */
public final class TestDatabase {

    private TestDatabase() {}

    public static String start() {
        try {
            DB db = DB.newEmbeddedDB(DBConfigurationBuilder.newBuilder().setPort(0).build());
            db.start();
            db.createDB("cricket_test");
            db.source("db/migration/V1__cricket_scorer_schema.sql", "cricket_test");
            return "jdbc:mysql://localhost:" + db.getConfiguration().getPort()
                    + "/cricket_test?useSSL=false&allowPublicKeyRetrieval=true";
        } catch (ManagedProcessException ex) {
            throw new IllegalStateException(ex);
        }
    }
}

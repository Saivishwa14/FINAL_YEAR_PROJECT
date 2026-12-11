import java.sql.*;
import java.util.*;

/** One-time compatibility repair and repeatable migration for a local InterviewIQ database. */
class ImportH2 {
    record Table(String name, String key, Map<String, String> references) {}
    private static final List<Table> TABLES = List.of(
            new Table("users", "id", Map.of()),
            new Table("resumes", "id", Map.of("user_id", "users")),
            new Table("interviews", "id", Map.of("user_id", "users")),
            new Table("interview_questions", "id", Map.of("interview_id", "interviews")),
            new Table("human_rating", "id", Map.of("question_id", "interview_questions", "rater_id", "users")),
            new Table("interview_recording", "question_id", Map.of("question_id", "interview_questions", "owner_id", "users")),
            new Table("latency_sample", "id", Map.of()));

    public static void main(String[] args) throws Exception {
        if (args.length != 1) throw new IllegalArgumentException("Supply the H2 file base path or --repair-only");
        String jdbc = env("SPRING_DATASOURCE_URL", "jdbc:postgresql://127.0.0.1:"
                + env("POSTGRES_PORT", "5432") + "/" + env("POSTGRES_DB", "ai_interview"));
        if (!jdbc.startsWith("jdbc:postgresql:")) throw new IllegalArgumentException("Target must be PostgreSQL");
        try (Connection target = DriverManager.getConnection(jdbc,
                env("SPRING_DATASOURCE_USERNAME", env("POSTGRES_USER", "ai_user")),
                env("SPRING_DATASOURCE_PASSWORD", env("POSTGRES_PASSWORD", "ai_password")))) {
            target.setAutoCommit(false);
            repair(target);
            if (!"--repair-only".equals(args[0])) {
                String source = java.nio.file.Path.of(args[0]).toAbsolutePath().normalize().toString().replace('\\', '/');
                try (Connection h2 = DriverManager.getConnection("jdbc:h2:file:" + source + ";IFEXISTS=TRUE;ACCESS_MODE_DATA=r",
                        env("H2_USERNAME", "sa"), env("H2_PASSWORD", "password"))) {
                    importTables(h2, target, source);
                }
            }
            target.commit();
        }
    }

    private static void repair(Connection target) throws SQLException {
        try (Statement sql = target.createStatement()) {
            sql.execute("""
                    create table if not exists interviewiq_data_upgrade (
                       name varchar(80) primary key
                    )
                    """);
            if (sql.executeUpdate("insert into interviewiq_data_upgrade values ('inline_text_v1') on conflict do nothing") == 0) return;
            repairText(sql, "resumes", "extracted_text");
            repairText(sql, "resumes", "analysis_results");
            repairText(sql, "interviews", "feedback");
            repairText(sql, "interview_questions", "evaluation_feedback");
        }
    }

    private static void repairText(Statement sql, String table, String column) throws SQLException {
        if (!exists(sql.getConnection(), "public", table)) {
            throw new SQLException("Initialize the PostgreSQL application schema before running this utility");
        }
        String command = "update " + table + " as target set " + column + " = convert_from(lo_get(large.oid), 'UTF8') "
                + "from pg_largeobject_metadata as large where target." + column + " = large.oid::text";
        System.out.printf("Repaired %s.%s: %d%n", table, column, sql.executeUpdate(command));
    }

    private static void importTables(Connection source, Connection target, String sourceKey) throws SQLException {
        try (Statement ddl = target.createStatement()) {
            ddl.execute("""
                    create table if not exists interviewiq_h2_import (
                      source_path text not null, table_name text not null,
                      old_id bigint not null, new_id bigint not null,
                      primary key (source_path, table_name, old_id)
                    )
                    """);
            ddl.execute("lock table interviewiq_h2_import in exclusive mode");
        }
        Map<String, Map<Long, Long>> imported = new HashMap<>();
        for (Table table : TABLES) {
            var ids = new HashMap<Long, Long>();
            imported.put(table.name(), ids);
            try (PreparedStatement lookup = target.prepareStatement(
                    "select old_id, new_id from interviewiq_h2_import where source_path = ? and table_name = ?")) {
                lookup.setString(1, sourceKey);
                lookup.setString(2, table.name());
                try (ResultSet prior = lookup.executeQuery()) {
                    while (prior.next()) ids.put(prior.getLong(1), prior.getLong(2));
                }
            }
            if (!exists(source, "PUBLIC", table.name().toUpperCase(Locale.ROOT))) continue;
            Set<String> targetColumns = columns(target, table.name());
            int added = 0;
            int skipped = 0;
            try (Statement select = source.createStatement();
                 ResultSet rows = select.executeQuery("select * from " + table.name())) {
                List<String> sourceColumns = new ArrayList<>();
                for (int i = 1; i <= rows.getMetaData().getColumnCount(); i++) {
                    String column = rows.getMetaData().getColumnName(i).toLowerCase(Locale.ROOT);
                    if (targetColumns.contains(column) && (!table.key().equals(column) || table.references().containsKey(column))) {
                        sourceColumns.add(column);
                    }
                }
                while (rows.next()) {
                    long oldId = rows.getLong(table.key());
                    if (ids.containsKey(oldId)) continue;
                    Map<String, Object> values = new LinkedHashMap<>();
                    boolean missingOwner = false;
                    for (String column : sourceColumns) {
                        Object value = rows.getObject(column);
                        String parent = table.references().get(column);
                        if (parent != null && value != null) {
                            value = imported.get(parent).get(((Number) value).longValue());
                            if (value == null) missingOwner = true;
                        }
                        if (value instanceof Clob clob) value = clob.getSubString(1, Math.toIntExact(clob.length()));
                        if (value instanceof Blob blob) value = blob.getBytes(1, Math.toIntExact(blob.length()));
                        values.put(column, value);
                    }
                    if (missingOwner || (table.name().equals("users") && accountConflict(target, values))) {
                        skipped++;
                        continue;
                    }
                    long newId = insert(target, table, values);
                    ids.put(oldId, newId);
                    try (PreparedStatement journal = target.prepareStatement("insert into interviewiq_h2_import values (?,?,?,?)")) {
                        journal.setString(1, sourceKey);
                        journal.setString(2, table.name());
                        journal.setLong(3, oldId);
                        journal.setLong(4, newId);
                        journal.executeUpdate();
                    }
                    added++;
                }
            }
            System.out.printf("%s: %d imported, %d skipped due to account conflicts or missing references%n", table.name(), added, skipped);
        }
    }

    private static boolean accountConflict(Connection target, Map<String, Object> values) throws SQLException {
        try (PreparedStatement query = target.prepareStatement(
                "select 1 from users where lower(username) = lower(?) or lower(email) = lower(?)")) {
            query.setObject(1, values.get("username"));
            query.setObject(2, values.get("email"));
            try (ResultSet match = query.executeQuery()) { return match.next(); }
        }
    }

    private static long insert(Connection target, Table table, Map<String, Object> values) throws SQLException {
        List<String> parameters = values.keySet().stream().map(key -> table.name().equals("interview_recording")
                && key.equals("contents") ? "lo_from_bytea(0,?)" : "?").toList();
        String sql = "insert into " + table.name() + "(" + String.join(",", values.keySet()) + ") values ("
                + String.join(",", parameters) + ") returning " + table.key();
        try (PreparedStatement insert = target.prepareStatement(sql)) {
            int index = 1;
            for (Object value : values.values()) insert.setObject(index++, value);
            try (ResultSet result = insert.executeQuery()) {
                if (!result.next()) throw new SQLException("Missing generated ID for " + table.name());
                return result.getLong(1);
            }
        }
    }

    private static boolean exists(Connection db, String schema, String table) throws SQLException {
        try (ResultSet found = db.getMetaData().getTables(null, schema, table, null)) { return found.next(); }
    }

    private static Set<String> columns(Connection db, String table) throws SQLException {
        Set<String> columns = new HashSet<>();
        try (ResultSet result = db.getMetaData().getColumns(null, "public", table, null)) {
            while (result.next()) columns.add(result.getString("COLUMN_NAME"));
        }
        return columns;
    }

    private static String env(String name, String fallback) {
        return System.getenv().getOrDefault(name, fallback);
    }
}

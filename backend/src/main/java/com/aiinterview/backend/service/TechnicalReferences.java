package com.aiinterview.backend.service;

import java.util.Locale;
import java.util.Map;
import static java.util.Map.entry;

final class TechnicalReferences {
    private record Fact(String question, String answer) {}

    private static final Map<String, Fact> FACTS = Map.ofEntries(
        entry("programming", new Fact("Why separate pure calculations from file or network operations?", "A pure function returns the same result for the same input and has no side effects. Put I/O at the boundary so calculations can be tested with ordinary values, while integration tests cover the I/O. For example, calculate an invoice total separately from saving it.")),
        entry("sql", new Fact("How do INNER JOIN and LEFT JOIN differ when a customer has no orders?", "An INNER JOIN returns rows only when both sides match. A LEFT JOIN keeps every customer and fills order columns with NULL when no order matches. In a grouped LEFT JOIN, COUNT(orders.id) returns zero for unmatched customers, whereas COUNT(*) counts the preserved customer row.")),
        entry("rest apis", new Fact("Why can a client generally retry PUT more safely than POST after a lost response?", "PUT is idempotent by HTTP semantics: applying the same request repeatedly has the same intended effect as applying it once. POST is not generally idempotent. An API can make POST retries safer by accepting and deduplicating an idempotency key.")),
        entry("data structures and algorithms", new Fact("When would you choose a hash map over a sorted array for repeated key lookup?", "A hash map generally provides expected O(1) lookup and needs extra space. A sorted array permits O(log n) binary search, preserves order, and supports range queries, but inserting into it can require O(n) movement.")),
        entry("system design", new Fact("How can a retry turn a successful order into a duplicate, and how would you prevent it?", "A server can commit an order before the client receives the response. A retry with a stable idempotency key lets the server return the saved result. Enforce uniqueness and store the result atomically with the order.")),
        entry("software testing", new Fact("What should a unit test and an integration test each verify for checkout?", "A unit test can exercise the price calculation with fixed inputs, including rounding and discount boundaries. An integration test verifies components working together, such as persisting an order and recording its total in the database.")),
        entry("version control", new Fact("When is git revert safer than git reset on a shared branch?", "Revert creates a new commit that reverses an earlier change without rewriting shared history. Reset moves the branch reference and can discard local state depending on its mode. Use revert for an already shared commit.")),
        entry("web development", new Fact("Why use a native button for an action instead of a clickable div?", "A native button has button semantics, keyboard activation and focus behavior built in. A clickable div requires manually recreating those behaviors. Use a link for navigation and a button for actions.")),
        entry("frontend frameworks", new Fact("Why should a component avoid storing a filtered copy of a list in state?", "The filtered list can usually be derived from the original list and current filter during rendering. Storing both makes it possible for them to drift out of sync. Memoize the derivation only when measured cost warrants it.")),
        entry("javascript or typescript", new Fact("What happens to TypeScript types when JavaScript runs?", "The compiler erases TypeScript types when it emits JavaScript. Static checks catch errors in source code, but external JSON still needs runtime validation before it is trusted as a particular type.")),
        entry("cloud platforms", new Fact("Why distribute an application across availability zones?", "Separate zones reduce the impact of a zone outage. Run replicas in multiple zones and remove unhealthy replicas with health checks. Data and dependencies also need redundancy, or they can remain single points of failure.")),
        entry("containers", new Fact("What is the difference between a container image and a running container?", "An image packages files and configuration used to start a process. A running container is an instance of that image, with process isolation and its own writable layer. Mount durable storage for data that must survive replacement.")),
        entry("ci/cd", new Fact("Why test and deploy the same built artifact?", "Deploying the exact artifact tested reduces differences introduced by rebuilding. Store it under an immutable version or digest and promote that reference between environments. Keep environment-specific settings outside the artifact.")),
        entry("linux", new Fact("What do the digits in chmod 640 mean?", "The owner has read and write permissions (4 + 2). The group can read (4), and others have no permissions (0). No execute permission is granted.")),
        entry("networking", new Fact("What are the roles of DNS and TCP when opening a typical HTTPS connection?", "DNS resolves a hostname to an address. For HTTPS over TCP, the client establishes a TCP connection to that address, negotiates TLS, and exchanges HTTP messages. HTTP/3 instead uses QUIC over UDP.")),
        entry("statistics", new Fact("Why can median be more representative than mean for skewed latency data?", "Extreme slow requests can pull the arithmetic mean upward. The median is the middle observation and is less affected by outliers. Report a tail percentile such as p95 alongside it to describe slow requests.")),
        entry("data visualization", new Fact("Which chart would you use to compare counts across categories?", "A bar chart uses a common baseline and makes lengths comparable. Start the value axis at zero for a standard bar chart, label the units, and order bars when the ordering conveys useful information.")),
        entry("python", new Fact("When is a generator preferable to a list comprehension?", "A generator produces values lazily and can process a stream without holding every result in memory. A list comprehension materializes all values, making them available for indexing and repeated iteration.")),
        entry("machine learning", new Fact("Why should preprocessing be fitted on training data only?", "Fitting preprocessing on validation or test data can leak information into training and inflate evaluation scores. Fit transformations on the training split, then apply those fitted transformations to validation and test data.")),
        entry("test automation", new Fact("Why use a condition-based wait in a browser test?", "Wait for an observable state such as an enabled button instead of sleeping a fixed interval. This reduces failures on slow runs and avoids wasting time on fast runs. Stop waiting at a bounded timeout.")),
        entry("mobile development", new Fact("How can a mobile app avoid losing an unfinished form when the OS stops the app?", "Persist the draft as inputs change or when the app is backgrounded. Restore it when the screen is recreated. Sensitive fields may need encrypted storage or should be excluded from persistence.")),
        entry("product discovery", new Fact("How would you test whether a reported customer problem is widespread?", "Interview users with different usage patterns, ask about recent behavior rather than hypothetical preferences, and compare the findings with usage or support data. Define the audience and the evidence that would change the decision.")),
        entry("product metrics", new Fact("How would you calculate funnel conversion from signup to activation?", "Define a signup cohort and activation event, choose a fixed time window, and divide unique eligible signups that activate within that window by total unique eligible signups. Compare cohorts with equivalent windows.")),
        entry("data pipelines", new Fact("How would you make an ETL job safe to rerun after a partial failure?", "Use stable source identifiers to deduplicate or upsert records, write results atomically where possible, and checkpoint only after a successful commit. Reprocessing the same input should leave the same final dataset.")),
        entry("spreadsheets", new Fact("When would you use a pivot table instead of sorting a list of transactions?", "A pivot table groups transactions and computes summaries such as total amount per department. Sorting changes the row order but does not calculate group totals. Check that the amount column is numeric and refresh after source changes."))
    );

    private TechnicalReferences() {}

    static LocalQuestions.Exercise exercise(String topic, int order, String difficulty) {
        String normalized = topic == null ? "" : topic.strip().toLowerCase(Locale.ROOT);
        Fact fact = FACTS.get(normalized);
        if (fact == null) {
            String key = switch (normalized) {
                case "postgresql", "mysql", "sqlite", "database" -> "sql";
                case "docker", "kubernetes" -> "containers";
                case "react", "angular", "vue" -> "frontend frameworks";
                case "git", "github" -> "version control";
                case "aws", "azure", "gcp" -> "cloud platforms";
                default -> java.util.List.of("programming", "sql", "software testing", "version control", "system design")
                        .get((order - 1) % 5);
            };
            fact = FACTS.get(key);
        }
        String followUp = "hard".equals(difficulty) ? " Include one trade-off or limitation." : "";
        return new LocalQuestions.Exercise(fact.question() + followUp, fact.answer(), null, null);
    }

    static boolean covers(String topic) {
        return topic != null && FACTS.containsKey(topic.strip().toLowerCase(Locale.ROOT));
    }
}

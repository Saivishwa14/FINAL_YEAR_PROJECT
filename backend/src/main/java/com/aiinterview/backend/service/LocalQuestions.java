package com.aiinterview.backend.service;

import java.util.List;
import java.util.SplittableRandom;

final class LocalQuestions {
    record Exercise(String question, String answer, String input, String output) {}
    private static final List<String> HR = List.of(
            "Tell me about yourself and your academic background.",
            "What are your strengths and weaknesses?",
            "Why do you want to join our organization?",
            "Describe a challenging situation in a project and how you resolved it.",
            "Where do you see yourself in five years?"
    );

    private LocalQuestions() {}

    static String behavioral(int order) {
        return HR.get(order - 1);
    }

    static String behavioralAnswer(int order) {
        return List.of(
            "Introduce yourself, give one relevant project and your specific contribution, then connect it to the role.",
            "Name a strength with a concrete example. Explain one skill you are improving and the progress you have made.",
            "Name something specific about the company or role, relate it to your experience, and explain how you could contribute.",
            "Describe the situation, your responsibility, the action you took, and the result using a real example.",
            "Describe skills you want to build, responsibilities you hope to earn, and how this role fits those goals."
        ).get(order - 1);
    }

    // Choose without replacement so one session never repeats a problem family.
    static int variant(long sessionId, int order, int count) {
        var choices = new java.util.ArrayList<Integer>();
        for (int i = 1; i <= count; i++) choices.add(i);
        java.util.Collections.shuffle(choices, new java.util.Random(sessionId * 1000003L));
        return choices.get((order - 1) % count);
    }

    static Exercise codingExercise(long sessionId, int order, String difficulty) {
        int n = new SplittableRandom(sessionId * 31 + order).nextInt(3, 19);
        int frequency = 2 + n % 2;
        int distinct = 2 + n % 3;
        int family = variant(sessionId, order, 10);
        if (family > 5) return sequenceExercise(sessionId, order, family, difficulty);
        Exercise exercise = switch (family) {
            case 1 -> new Exercise("Read a JSON array of integers. Print two zero-based indices whose values sum to " + n
                    + ". If multiple pairs exist, choose the earliest second index, then earliest first index. Print [] if none exists.",
                    """
                    const a = JSON.parse(input);
                    const seen = new Map();
                    let pair = [];
                    for (let j = 0; j < a.length; j++) {
                      const i = seen.get(%d - a[j]);
                      if (i !== undefined) { pair = [i, j]; break; }
                      if (!seen.has(a[j])) seen.set(a[j], j);
                    }
                    console.log(JSON.stringify(pair));
                    """.formatted(n), "[1," + (n-1) + ",0]", "[0,1]");
            case 2 -> new Exercise("Read a JSON string and print its first character that occurs exactly " + frequency + " times, or print NONE.",
                    """
                    const chars = [...JSON.parse(input)];
                    const counts = new Map();
                    for (const c of chars) counts.set(c, (counts.get(c) || 0) + 1);
                    console.log(chars.find(c => counts.get(c) === %d) ?? 'NONE');
                    """.formatted(frequency), "\"banana\"", frequency == 2 ? "n" : "a");
            case 3 -> new Exercise("Read a JSON array of at least three integers. Print the maximum sum of any three consecutive elements.",
                    """
                    const a = JSON.parse(input);
                    let sum = a[0] + a[1] + a[2], best = sum;
                    for (let i = 3; i < a.length; i++) {
                      sum += a[i] - a[i - 3];
                      best = Math.max(best, sum);
                    }
                    console.log(best);
                    """, "[1,2,-1," + n + ",4]", String.valueOf(n+3));
            case 4 -> new Exercise("Read a JSON array of integers. Print its " + distinct
                    + " smallest distinct values in a sorted JSON array, or all distinct values if fewer exist.",
                    """
                    const a = JSON.parse(input);
                    console.log(JSON.stringify([...new Set(a)].sort((a, b) => a - b).slice(0, %d)));
                    """.formatted(distinct), "[5,1,5,3,2]", List.of("[1,2]", "[1,2,3]", "[1,2,3,5]").get(distinct - 2));
            default -> new Exercise("Read a JSON array of timestamps sorted in ascending order. Print the number of adjacent gaps greater than " + n + " seconds.",
                    """
                    const times = JSON.parse(input);
                    let count = 0;
                    for (let i = 1; i < times.length; i++) if (times[i] - times[i-1] > %d) count++;
                    console.log(count);
                    """.formatted(n), "[0," + n + "," + (n*2+1) + "]", "1");
        };
        String instructions = switch (difficulty) {
            case "easy" -> " You can start with the sample and build a simple solution.";
            case "hard" -> " Consider large inputs and edge cases when choosing your algorithm.";
            default -> "";
        };
        return new Exercise(exercise.question() + instructions, exercise.answer(), exercise.input(), exercise.output());
    }

    private static Exercise sequenceExercise(long id, int order, int family, String difficulty) {
        var rng = new SplittableRandom(id * 73 + order);
        int limit = rng.nextInt(2, 10);
        int size = switch (difficulty) {
            case "hard" -> 14;
            case "easy" -> 5;
            default -> 8;
        };
        int[] values = rng.ints(size, -10, 21).toArray();
        String input = java.util.Arrays.stream(values).mapToObj(Integer::toString)
                .collect(java.util.stream.Collectors.joining(" "));
        String prompt = "Read one line of space-separated integers (1 to 100000 values, each between -1000 and 1000). ";
        String prefix = "const a = input.trim().split(/\\s+/).map(Number);\n";
        String task;
        String solution;
        long result = 0;
        switch (family) {
            case 6 -> {
                task = "Print the sum of all values strictly greater than " + limit + ".";
                solution = "console.log(a.reduce((sum, x) => x > " + limit + " ? sum + x : sum, 0));";
                for (int x : values) if (x > limit) result += x;
            }
            case 7 -> {
                task = "Print the number of distinct multiples of " + limit + ", including zero if present.";
                solution = "console.log(new Set(a.filter(x => x % " + limit + " === 0)).size);";
                result = java.util.Arrays.stream(values).filter(x -> x % limit == 0).distinct().count();
            }
            case 8 -> {
                task = "Print the length of the longest consecutive run of values below " + limit + ".";
                solution = "let run = 0, best = 0;\nfor (const x of a) {\n  run = x < " + limit
                        + " ? run + 1 : 0;\n  best = Math.max(best, run);\n}\nconsole.log(best);";
                int run = 0;
                for (int x : values) {
                    run = x < limit ? run + 1 : 0;
                    result = Math.max(result, run);
                }
            }
            case 9 -> {
                task = "Print the sum of absolute differences between consecutive values. Print 0 for one value.";
                solution = "let total = 0;\nfor (let i = 1; i < a.length; i++) total += Math.abs(a[i] - a[i-1]);\nconsole.log(total);";
                for (int i = 1; i < size; i++) result += Math.abs(values[i] - values[i-1]);
            }
            default -> {
                task = "Print the maximum sum of a nonempty contiguous subarray.";
                solution = "let sum = a[0], best = sum;\nfor (const x of a.slice(1)) {\n  sum = Math.max(x, sum + x);\n  best = Math.max(best, sum);\n}\nconsole.log(best);";
                result = Long.MIN_VALUE;
                for (int i = 0; i < size; i++) {
                    long sum = 0;
                    for (int j = i; j < size; j++) {
                        sum += values[j];
                        result = Math.max(result, sum);
                    }
                }
            }
        }
        return new Exercise(prompt + task, prefix + solution, input, Long.toString(result));
    }

    static String aptitudeAnswer(long sessionId, int order) {
        int n = new SplittableRandom(sessionId * 31 + order).nextInt(3, 19), q = n * 5 + 7;
        return switch (order) {
            case 1 -> "New price = " + q + " × (1 + " + n + "/100) = ₹"
                    + java.math.BigDecimal.valueOf((long) q * (100 + n), 2).toPlainString() + ".";
            case 2 -> "Speed = distance ÷ time = " + (60*q) + "/" + n + " km/h.";
            case 3 -> "Probability = red balls ÷ total balls = " + n + "/" + q + ".";
            case 4 -> "The team completes " + (q*(n+3)) + "/" + n + " tasks' worth of work, or " + (q*(n+3)/n) + " whole tasks.";
            default -> "New mean = (4 × " + q + " + " + (q+n) + ") ÷ 5 = " + (5*q+n) + "/5.";
        };
    }

    static String generate(String type, String topic, long sessionId, int order, String difficulty, String previous) {
        var random = new SplittableRandom(sessionId * 31 + order);
        int example = random.nextInt(3, 19);
        String prompt = switch (type) {
            case "CODING" -> coding(order, difficulty, example);
            case "APTITUDE" -> aptitude(order, difficulty, example);
            default -> technical(topic, order, difficulty, example);
        };
        if (previous == null || previous.isBlank() || "APTITUDE".equals(type) || "GAPS".equals(type)) return prompt;
        String excerpt = previous.strip().replaceAll("\\s+", " ");
        excerpt = excerpt.substring(0, Math.min(100, excerpt.length()));
        return prompt + " If relevant, explain how your earlier point about \"" + excerpt + "\" applies.";
    }

    private static String coding(int order, String difficulty, int value) {
        String problem = switch (order) {
            case 1 -> "Given a list of integers, return any pair of distinct indices whose values sum to " + value + ", or report that none exists.";
            case 2 -> "Given a string, return the first character that occurs exactly " + (value % 3 + 1) + " times.";
            case 3 -> "Given a list of integers and a window of size " + (value % 4 + 2) + ", return the maximum sum of a contiguous window.";
            case 4 -> "Given a list of integers, return the first " + (value % 5 + 2) + " distinct values in sorted order, or all values if fewer exist.";
            default -> "Given an array of timestamps and a threshold of " + value + " seconds, count adjacent events with gaps greater than the threshold.";
        };
        return problem + switch (difficulty) {
            case "easy" -> " Walk through a small example and write pseudocode.";
            case "hard" -> " Give an efficient implementation, justify its complexity, and cover edge cases.";
            default -> " Describe your algorithm, its time complexity, and a test case.";
        };
    }

    private static String aptitude(int order, String difficulty, int value) {
        int quantity = value * 5 + 7;
        String problem = switch (order) {
            case 1 -> "A product costs ₹" + quantity + ". Its price increases by " + value + "%. What is the new price?";
            case 2 -> "A train travels " + quantity + " km in " + value + " minutes. What is its average speed in km/h?";
            case 3 -> "A box has " + quantity + " balls, of which " + value + " are red. What is the probability of drawing one red ball uniformly at random?";
            case 4 -> "A team completes " + quantity + " identical tasks in " + value + " hours. How many can it complete in " + (value + 3) + " hours at the same rate?";
            default -> "The mean of four numbers is " + quantity + ". After adding the number " + (quantity + value) + ", what is the new mean?";
        };
        return switch (difficulty) {
            case "easy" -> problem + " Show your calculation.";
            case "hard" -> problem + " Explain how you would verify your answer with a second calculation.";
            default -> problem + " Show your calculation and state any assumption you made.";
        };
    }

    private static String technical(String topic, int order, String difficulty, int example) {
        String setting = switch (example % 3) {
            case 0 -> "an internal dashboard";
            case 1 -> "an online booking system";
            default -> "a reporting service";
        };
        return switch (difficulty) {
            case "easy" -> "What does " + topic + " help you do? Give an example from " + setting + ".";
            case "hard" -> "How would you apply " + topic + " to " + setting + " if demand grew by " + example
                    + " times? Discuss trade-offs and how you would test a failure scenario.";
            default -> switch (order % 2) {
                case 0 -> "What common mistake would you watch for when using " + topic + " in " + setting + ", and how would you catch it?";
                default -> "How would you use " + topic + " in " + setting + "? Describe the steps and how you would verify the result.";
            };
        };
    }
}

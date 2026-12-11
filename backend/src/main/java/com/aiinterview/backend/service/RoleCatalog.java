package com.aiinterview.backend.service;

import org.springframework.stereotype.Service;
import java.util.*;
import java.util.regex.Pattern;

@Service
public class RoleCatalog {
    public record Skill(String name, List<String> aliases) {}
    public record Role(String name, List<Skill> skills) {}
    public record Company(String name, List<Role> roles) {}
    public record Evidence(String skill, String excerpt) {}
    public record Match(String company, String role, int found, int total, int coveragePercent, String suitability,
                        List<Evidence> evidence, List<String> missing) {}

    private static final Skill PROGRAMMING = skill("Programming", "Java", "Python", "JavaScript", "TypeScript", "C++", "C#", "Golang");
    private static final Skill SQL = skill("SQL", "PostgreSQL", "MySQL", "SQLite", "T-SQL");
    private static final Skill API = skill("REST APIs", "REST API", "RESTful", "ASP.NET Web API", "FastAPI");
    private static final Skill DSA = skill("Data structures and algorithms", "data structures", "algorithms", "DSA");
    private static final Skill DESIGN = skill("System design", "distributed systems", "software architecture", "microservices");
    private static final Skill TEST = skill("Software testing", "unit tests", "unit testing", "JUnit", "pytest", "test cases", "QA");
    private static final Skill GIT = skill("Version control", "Git", "GitHub", "GitLab");
    private static final Skill WEB = skill("Web development", "HTML", "HTML5", "CSS", "CSS3");
    private static final Skill UI = skill("Frontend frameworks", "React", "ReactJS", "Angular", "Vue", "Next.js");
    private static final Skill JS = skill("JavaScript or TypeScript", "JavaScript", "TypeScript", "ECMAScript");
    private static final Skill CLOUD = skill("Cloud platforms", "AWS", "Azure", "GCP", "Google Cloud");
    private static final Skill CONTAINERS = skill("Containers", "Docker", "Kubernetes", "Podman", "OpenShift");
    private static final Skill CI = skill("CI/CD", "continuous integration", "GitHub Actions", "Jenkins", "Azure Pipelines", "GitLab CI");
    private static final Skill LINUX = skill("Linux", "Ubuntu", "Red Hat", "Bash", "shell scripting");
    private static final Skill NETWORK = skill("Networking", "TCP/IP", "DNS", "computer networks", "network administration");
    private static final Skill STATS = skill("Statistics", "statistical analysis", "regression", "hypothesis testing");
    private static final Skill BI = skill("Data visualization", "Tableau", "Power BI", "Looker", "Matplotlib");
    private static final Skill PY = skill("Python", "pandas", "NumPy");
    private static final Skill ML = skill("Machine learning", "scikit-learn", "TensorFlow", "PyTorch", "XGBoost");
    private static final Skill AUTO = skill("Test automation", "Selenium", "Playwright", "Cypress", "Appium", "REST Assured");
    private static final Skill MOBILE = skill("Mobile development", "Android", "Kotlin", "iOS", "Swift", "Flutter", "React Native");
    private static final Skill PRODUCT = skill("Product discovery", "user research", "product design", "customer interviews");
    private static final Skill METRICS = skill("Product metrics", "KPIs", "funnel analysis", "cohort analysis", "A/B testing");
    private static final Skill PIPELINE = skill("Data pipelines", "ETL", "ELT", "Airflow", "Spark", "dbt");
    private static final Skill EXCEL = skill("Spreadsheets", "Excel", "Google Sheets", "pivot tables");

    private static final List<Skill> SOFTWARE = List.of(PROGRAMMING, DSA, TEST, GIT);
    private static final List<Skill> BACKEND = List.of(PROGRAMMING, API, SQL, TEST, DESIGN);
    private static final List<Skill> FRONTEND = List.of(WEB, JS, UI, API, TEST);
    private static final List<Skill> DEVOPS = List.of(CLOUD, CONTAINERS, CI, LINUX, NETWORK);
    private static final List<Skill> ANALYST = List.of(SQL, PY, STATS, BI, EXCEL);
    private static final List<Skill> QA = List.of(TEST, AUTO, API, SQL, CI);
    private static final List<Skill> SYSTEMS = List.of(LINUX, NETWORK, CLOUD, PROGRAMMING);
    private static final List<Skill> DATA = List.of(PY, SQL, PIPELINE, CLOUD, GIT);

    private static final List<Company> COMPANIES = List.of(
            company("TCS", role("TCS Ninja", SOFTWARE), role("TCS Digital", BACKEND), role("Systems Engineer", SYSTEMS)),
            company("Infosys", role("Systems Engineer", SOFTWARE), role("Digital Specialist Engineer", FRONTEND), role("Specialist Programmer", BACKEND)),
            company("Wipro", role("Project Engineer", SOFTWARE), role("Wipro Star", BACKEND)),
            company("Cognizant", role("Programmer Analyst", BACKEND), role("GenC Elevate", FRONTEND)),
            company("Reliance Jio", role("Software Development Engineer", BACKEND), role("Cloud & DevOps Engineer", DEVOPS)),
            company("Flipkart", role("SDE-1", SOFTWARE), role("UI Engineer I", FRONTEND), role("Data Analyst", ANALYST)),
            company("Zomato", role("Software Engineer", BACKEND), role("Mobile Developer (iOS/Android)", List.of(MOBILE, API, TEST, GIT))),
            company("Swiggy", role("SDE-1", BACKEND), role("QA Automation Engineer", QA)),
            company("Paytm", role("Backend Engineer", BACKEND), role("DevOps Engineer", DEVOPS)),
            company("Zoho", role("Software Developer", SOFTWARE), role("Frontend Web Developer", FRONTEND)),
            company("Freshworks", role("Software Engineer", BACKEND), role("Product Analyst", List.of(SQL, METRICS, BI, EXCEL))),
            company("Accenture", role("Application Development Associate", SOFTWARE), role("Data Engineer", DATA), role("Test Automation Engineer", QA)),
            company("Capgemini", role("Software Engineer", SOFTWARE), role("Cloud Engineer", DEVOPS), role("Data Analyst", ANALYST)),
            company("HCLTech", role("Software Engineer", BACKEND), role("Infrastructure Engineer", SYSTEMS)),
            company("Tech Mahindra", role("Software Engineer", SOFTWARE), role("Network Engineer", SYSTEMS)),
            company("Amazon", role("Software Development Engineer", BACKEND), role("Business Analyst", ANALYST), role("Data Engineer", DATA)),
            company("Microsoft", role("Software Engineer", SOFTWARE), role("Cloud Solution Architect", DEVOPS), role("Data Scientist", List.of(PY, SQL, STATS, ML))),
            company("Google", role("Software Engineer", SOFTWARE), role("Site Reliability Engineer", DEVOPS), role("Product Manager", List.of(PRODUCT, METRICS, STATS))),
            company("IBM", role("Application Developer", BACKEND), role("Data Scientist", List.of(PY, SQL, STATS, ML))),
            company("Deloitte", role("Technology Analyst", SOFTWARE), role("Data Analyst", ANALYST)),
            company("Oracle", role("Software Developer", BACKEND), role("Database Administrator", List.of(SQL, LINUX, CLOUD))),
            company("Salesforce", role("Software Engineer", BACKEND), role("Frontend Engineer", FRONTEND)),
            company("General", role("General SDE", SOFTWARE), role("General QA", QA), role("General PM", List.of(PRODUCT, METRICS, STATS)),
                    role("Frontend Developer", FRONTEND), role("Backend Developer", BACKEND), role("Data Analyst", ANALYST),
                    role("Data Engineer", DATA), role("Machine Learning Engineer", List.of(PY, ML, STATS, PIPELINE, GIT)), role("DevOps Engineer", DEVOPS))
    );

    public List<Company> companies() { return COMPANIES; }

    public Role requireRole(String company, String role) {
        return findRole(company, role)
                .orElseThrow(() -> new IllegalArgumentException("Choose a listed role for the selected company"));
    }

    Optional<Role> findRole(String company, String role) {
        return COMPANIES.stream().filter(c -> c.name().equals(company)).flatMap(c -> c.roles().stream())
                .filter(r -> r.name().equals(role)).findFirst();
    }

    public Match match(String company, String role, String resume) {
        Role target = requireRole(company, role);
        if (resume == null || resume.isBlank()) throw new IllegalArgumentException("Upload a resume with readable text first");
        List<Evidence> evidence = new ArrayList<>();
        List<String> missing = new ArrayList<>();
        for (Skill skill : target.skills()) {
            String alternatives = skill.aliases().stream().map(Pattern::quote).collect(java.util.stream.Collectors.joining("|"));
            var matcher = Pattern.compile("(?iu)(?<![\\p{L}\\p{N}_])(?:" + alternatives + ")(?![\\p{L}\\p{N}_])")
                    .matcher(resume);
            if (matcher.find()) {
                int start = Math.max(0, matcher.start() - 45);
                int end = Math.min(resume.length(), matcher.end() + 55);
                evidence.add(new Evidence(skill.name(), resume.substring(start, end).replaceAll("\\s+", " ").strip()));
            } else {
                missing.add(skill.name());
            }
        }
        int percent = Math.round(100f * evidence.size() / target.skills().size());
        String suitability = percent >= 80 ? "strong" : percent >= 50 ? "partial" : "limited";
        return new Match(company, role, evidence.size(), target.skills().size(), percent, suitability, evidence, missing);
    }

    private static Skill skill(String name, String... aliases) {
        var terms = new ArrayList<>(List.of(aliases));
        terms.add(name);
        return new Skill(name, List.copyOf(terms));
    }

    private static Role role(String name, List<Skill> skills) { return new Role(name, skills); }
    private static Company company(String name, Role... roles) { return new Company(name, List.of(roles)); }
}

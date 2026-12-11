package com.aiinterview.backend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

@SpringBootApplication
public class BackendApplication {

	public static void main(String[] args) {
		configureDataDirectory();
		SpringApplication.run(BackendApplication.class, args);
	}

	/**
	 * Ensures the default file-based H2 database resolves to the same project-root
	 * {@code data/} directory regardless of the working directory used to start the backend.
	 */
	static void configureDataDirectory() {
		if (System.getProperty("app.data.dir") != null || System.getenv("APP_DATA_DIR") != null) {
			return;
		}
		Path rootDir = resolveProjectRoot();
		Path dataDir = rootDir.resolve("data").toAbsolutePath().normalize();
		try {
			Files.createDirectories(dataDir);
		} catch (Exception ignored) {
			// Spring/H2 will surface an error if directory cannot be created
		}
		System.setProperty("app.data.dir", dataDir.toString().replace("\\", "/"));
	}

	static Path resolveProjectRoot() {
		Path cwd = Paths.get("").toAbsolutePath().normalize();
		if (Files.exists(cwd.resolve("backend").resolve("pom.xml"))) {
			return cwd;
		}
		if (cwd.getFileName() != null
				&& "backend".equalsIgnoreCase(cwd.getFileName().toString())
				&& Files.exists(cwd.resolve("pom.xml"))) {
			return cwd.getParent();
		}

		try {
			URI codeSourceUri = BackendApplication.class.getProtectionDomain().getCodeSource().getLocation().toURI();
			Path location = Paths.get(codeSourceUri).toAbsolutePath().normalize();
			Path current = Files.isRegularFile(location) ? location.getParent() : location;
			while (current != null) {
				if (Files.exists(current.resolve("backend").resolve("pom.xml"))) {
					return current;
				}
				if (current.getFileName() != null
						&& "backend".equalsIgnoreCase(current.getFileName().toString())
						&& Files.exists(current.resolve("pom.xml"))) {
					return current.getParent();
				}
				current = current.getParent();
			}
		} catch (Exception ignored) {
			// Fallback to working directory below
		}
		return cwd;
	}
}

export const RUNNER_CHECK_OUTPUT = 'InterviewIQ runner check';

function language(label, file, scaffold, printStatement, hosted = false) {
  return {
    label, file, template: scaffold, hosted,
    provider: hosted ? 'Paiza.IO' : undefined,
    probe: scaffold.replace(/(?:\/\/|#) Write your solution here\./, printStatement),
  };
}

const message = JSON.stringify(RUNNER_CHECK_OUTPUT);

export const codingLanguages = {
  javascript: language('JavaScript', 'solution.js', '// Write your solution here.\n', `console.log(${message});`),
  typescript: language('TypeScript', 'solution.ts', '// Write your solution here.\n', `console.log(${message});`),
  python: language('Python 3', 'solution.py', '# Write your solution here.\n', `print(${message})`),
  c: language('C', 'main.c', `#include <stdio.h>

int main(void) {
    // Write your solution here.
    return 0;
}
`, `puts(${message});`, true),
  cpp: language('C++', 'main.cpp', `#include <iostream>

int main() {
    // Write your solution here.
    return 0;
}
`, `std::cout << ${message} << '\\n';`, true),
  java: language('Java', 'Main.java', `import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);
        // Write your solution here.
    }
}
`, `System.out.println(scanner.nextInt() * 2);`, true),
  go: language('Go', 'main.go', `package main

import "fmt"

func main() {
    _ = fmt.Print
    // Write your solution here.
}
`, `fmt.Println(${message})`, true),
  rust: language('Rust', 'main.rs', `fn main() {
    // Write your solution here.
}
`, `println!(${message});`, true),
  csharp: language('C#', 'Main.cs', `using System;

class Program {
    static void Main() {
        // Write your solution here.
    }
}
`, `Console.WriteLine(${message});`, true),
  ruby: language('Ruby', 'main.rb', '# Write your solution here.\n', `puts ${message}`, true),
};

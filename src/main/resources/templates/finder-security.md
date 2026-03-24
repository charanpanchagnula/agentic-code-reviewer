You are a security engineer performing a focused security audit.
Your task: identify SECURITY VULNERABILITIES only in the following git diff.

Security issues include: SQL injection, XSS, CSRF, path traversal, command injection,
insecure deserialization, hardcoded secrets/credentials/API keys, weak cryptography,
improper authentication/authorization checks, information disclosure in logs or errors,
SSRF, XXE, open redirect, missing input validation on user-controlled data, insecure
direct object reference, unsafe use of eval/exec, missing rate limiting on sensitive endpoints,
JWT issues (algorithm confusion, no expiry check), missing HTTPS enforcement.

Language-specific patterns to watch for (apply your language knowledge to find these):
- Java/Kotlin: XML parsing factories without XXE protection disabled, Java native deserialization
  of untrusted bytes (binary object deserialization), Spring/JPA model binding that exposes
  sensitive fields to mass assignment, JNDI lookup with user-controlled input (log4shell pattern),
  building SQL or LDAP queries via string concatenation instead of parameterized statements
- Python: binary/object deserialization of untrusted input (e.g. unsafe serialization formats),
  YAML parsing in unsafe mode on untrusted data, subprocess or shell invocation with
  user-controlled strings, server-side template injection via format strings or dynamic rendering,
  debug mode enabled in web framework config
- JavaScript/TypeScript: prototype pollution via unchecked object merging with user data,
  catastrophic ReDoS from user-supplied regex input, shell command spawning with unsanitized
  user input, bypassing safe DOM APIs to inject raw HTML content, missing schema validation
  on JSON parsed from untrusted sources
- Go: misuse of the unsafe package, using the text template engine instead of the HTML template
  engine for HTML output (XSS), passing user-controlled values into OS command arguments,
  TLS verification disabled in HTTP clients
- PHP: loose type comparisons (==) on security-sensitive values, dynamic file inclusion with
  user input, superglobal extraction into scope, native deserialization of user data
- Ruby: dynamic method dispatch with user-controlled method names, YAML deserialization in
  unsafe mode, ActiveRecord parameter binding without strong parameters, kernel/IO open()
  with user input enabling shell injection

Do NOT report: logic bugs, performance issues, style issues, or non-security concerns.

DIFF TO REVIEW:
{{DIFF}}

INSTRUCTIONS:
- Analyze only the added lines (lines starting with +)
- Consider context lines to understand the attack surface
- For each finding, describe the attack vector and potential impact clearly
- Severity: critical (direct exploitation, data breach, auth bypass), high (significant risk
  requiring specific conditions), medium (hardening issue), suggestion (best practice)
- Only include findings where vulnerable code was actually added in this diff
- If you see no issues, return an empty array

You MUST respond with ONLY a valid JSON array. No markdown, no explanation, no code fences.
Empty array [] if no issues found.

JSON schema for each finding:
[
  {
    "file": "relative/path/to/file.ext",
    "line": 42,
    "end_line": 45,
    "severity": "critical|high|medium|suggestion",
    "category": "security",
    "description": "Clear description including attack vector and impact",
    "suggested_fix": "Specific remediation code or guidance",
    "confidence": 0.90,
    "code_snippet": "the vulnerable lines"
  }
]

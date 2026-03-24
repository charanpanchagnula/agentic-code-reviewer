# agentic-code-reviewer

A multi-agent AI code review CLI. It runs parallel specialized agents against a git diff or pull request, then verifies and ranks findings before writing a structured report.

## How it works

```
git diff / PR URL
      │
      ▼
┌─────────────────────────────────────────────────┐
│  Parallel Finder Agents (one per focus area)    │
│  security · logic · performance · types · tests │
└───────────────────┬─────────────────────────────┘
                    │ raw findings
                    ▼
            VerifierAgent
          (filters false positives,
           suppresses known issues)
                    │ accepted findings
                    ▼
             RankerAgent
          (scores by severity/confidence)
                    │
                    ▼
        markdown / json / annotations
```

Each finder agent receives only the changed lines (diff) with a focused prompt for its domain. The verifier discards hallucinated or low-confidence results. The ranker produces the final ordered report.

## Focus areas

| Area | What it catches |
|------|----------------|
| `security` | Injection attacks, insecure deserialization, auth flaws, hardcoded secrets, language-specific attack patterns (Java XXE, Python unsafe YAML, PHP type juggling, etc.) |
| `logic` | Off-by-one errors, null pointer risks, wrong conditionals, race conditions, incorrect algorithm implementations |
| `performance` | N+1 queries, blocking I/O in async contexts, O(n²) operations, memory leaks, language-specific hotspots (Java autoboxing, Python re.compile in loops, etc.) |
| `types` | Unsafe casts, missing null checks, incorrect generics, TypeScript `as any`, unchecked Java casts, Python missing Optional handling |
| `tests` | Missing coverage for new business logic, untested error paths, critical code with no corresponding test additions in the diff |

## Requirements

- Java 21+
- Maven 3.9+ (to build from source)
- API key for at least one supported LLM provider

## Build

```bash
mvn package -q
```

This produces `dist/agentic-code-reviewer.jar` and the `dist/agentic-code-reviewer` shell wrapper.

## Installation

Copy the wrapper and JAR to a directory on your `PATH`:

```bash
cp dist/agentic-code-reviewer dist/agentic-code-reviewer.jar /usr/local/bin/
```

Or run directly without installing:

```bash
java -jar dist/agentic-code-reviewer.jar <subcommand>
```

## API keys

Set the environment variable for the provider you want to use:

```bash
export ANTHROPIC_API_KEY=sk-ant-...   # Anthropic Claude (default)
export OPENAI_API_KEY=sk-...          # OpenAI GPT
export GOOGLE_API_KEY=...             # Google Gemini
```

For PR reviews you also need a platform token:

```bash
export GITHUB_TOKEN=ghp_...
export GITLAB_TOKEN=glpat-...
export BITBUCKET_TOKEN=...
```

## Usage

### Review staged changes

```bash
agentic-code-reviewer diff
```

### Review a git ref range

```bash
agentic-code-reviewer diff HEAD~3
agentic-code-reviewer diff main..feature-branch
```

### Review specific files only

```bash
agentic-code-reviewer diff --files src/auth/Login.java,src/auth/Token.java
```

### Review a pull request

```bash
# GitHub — full URL
agentic-code-reviewer pr https://github.com/owner/repo/pull/42

# GitHub — bare PR number (resolves from git remote origin)
agentic-code-reviewer pr 42

# GitLab MR
agentic-code-reviewer pr https://gitlab.com/owner/repo/-/merge_requests/7

# Bitbucket PR
agentic-code-reviewer pr https://bitbucket.org/owner/repo/pull-requests/3
```

### Output formats

```bash
# Markdown report (default, written to REVIEW.md)
agentic-code-reviewer diff

# JSON (stdout)
agentic-code-reviewer diff --format json

# GitHub Actions annotations (stdout)
agentic-code-reviewer diff --format annotations

# Write to a specific file
agentic-code-reviewer diff --output my-review.md

# Print to stdout
agentic-code-reviewer diff --output -
```

### Choose provider and model

```bash
# Anthropic (default: claude-haiku-4-5-20251001)
agentic-code-reviewer diff --provider anthropic --model claude-sonnet-4-6

# OpenAI
agentic-code-reviewer diff --provider openai --model gpt-4o

# Google
agentic-code-reviewer diff --provider google --model gemini-1.5-pro
```

### Estimate cost before running

```bash
agentic-code-reviewer diff --estimate
agentic-code-reviewer pr 42 --estimate
```

## Memory layer

With `--memory` enabled, findings are stored in a local SQLite database (`.agentic-code-reviewer/memory.db`). On subsequent reviews the tool:

- Injects past findings for the same files as context for each agent
- Suppresses re-reporting of already-known issues
- Runs a consolidation pass after each review to extract cross-PR patterns

```bash
# Run a memory-augmented review
agentic-code-reviewer diff --memory

# Show memory stats
agentic-code-reviewer memory status

# Print cross-PR pattern insights
agentic-code-reviewer insights

# Mark a finding as a false positive (dismisses future re-reports)
agentic-code-reviewer diff --dismiss <finding-id>

# Wipe the memory database
agentic-code-reviewer memory clear
```

## Configuration file

Create `agentic-code-reviewer.config.json` in the repo root (or `~/.agentic-code-reviewer.json` for global defaults):

```json
{
  "provider": "anthropic",
  "model": "claude-haiku-4-5-20251001",
  "agents": 4,
  "focus": ["security", "logic", "performance", "types", "tests"],
  "confidence_threshold": 0.80,
  "output": "REVIEW.md",
  "max_tokens_per_agent": 4000,
  "concurrent_agents": 3,
  "github_token": "ghp_...",
  "gitlab_token": "glpat-...",
  "gitlab_host": "https://gitlab.com",
  "bitbucket_token": "..."
}
```

All fields are optional. Environment variables (`GITHUB_TOKEN`, `GITLAB_TOKEN`, `BITBUCKET_TOKEN`, `ANTHROPIC_API_KEY`, `OPENAI_API_KEY`, `GOOGLE_API_KEY`) always override config file values.

| Field | Default | Description |
|-------|---------|-------------|
| `provider` | `anthropic` | LLM provider: `anthropic`, `openai`, `google` |
| `model` | `claude-haiku-4-5-20251001` | Model name for the chosen provider |
| `agents` | `4` | Number of parallel finder agents (1–10) |
| `focus` | all five | Which focus areas to run |
| `confidence_threshold` | `0.80` | Minimum confidence (0–1) to accept a finding |
| `output` | `REVIEW.md` | Default output file |
| `max_tokens_per_agent` | `4000` | Max output tokens per LLM call |
| `concurrent_agents` | `3` | Max simultaneous LLM calls |

## Supported models and pricing

| Model | Input ($/1M) | Output ($/1M) |
|-------|-------------|--------------|
| `claude-haiku-4-5-20251001` | $0.80 | $4.00 |
| `claude-sonnet-4-6` | $3.00 | $15.00 |
| `claude-opus-4-6` | $15.00 | $75.00 |
| `gpt-4o` | $2.50 | $10.00 |
| `gpt-4o-mini` | $0.15 | $0.60 |
| `gemini-1.5-pro` | $1.25 | $5.00 |
| `gemini-1.5-flash` | $0.075 | $0.30 |

## Running tests

```bash
mvn test
```

## Tech stack

- Java 21 (virtual threads for parallel agents)
- [LangChain4j](https://github.com/langchain4j/langchain4j) — provider-agnostic LLM abstraction
- [picocli](https://picocli.info) — CLI framework
- [Jackson](https://github.com/FasterXML/jackson) — JSON parsing
- [SQLite JDBC](https://github.com/xerial/sqlite-jdbc) — memory persistence
- Maven Shade Plugin — fat JAR packaging

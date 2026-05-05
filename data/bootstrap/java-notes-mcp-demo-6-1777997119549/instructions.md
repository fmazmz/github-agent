# Agent Execution Instructions

## Context
- Repository: fmazmz/java-notes-mcp-demo-6
- Prompt: Build a production ready Java Spring Boot invoicing web app with REST API and JWT auth

## Mission
Deliver this project in safe, reviewable slices while preserving architecture quality, test coverage, and operational readiness.

## Operating Procedure
1. Read this file and `plan.md` before starting any issue.
2. Pick one issue in dependency order (lowest blocking risk first).
3. Define acceptance criteria and implementation notes in issue comments.
4. Implement with tests and open a draft PR linked to the issue.
5. Request review from QA/Review agent and resolve findings.
6. Merge only after checks pass and rollout notes are documented.
7. At issue start/end, update `docs/context-log.md` with:
   - current issue number
   - decisions taken and rationale
   - blockers and open questions
   - next immediate step for the next agent run

## Issue Queue
- #1 Stakeholder and Requirements Analysis (https://github.com/fmazmz/java-notes-mcp-demo-6/issues/1)
- #2 Define High-level Architecture (https://github.com/fmazmz/java-notes-mcp-demo-6/issues/2)
- #3 Select Technology Platform and Tools (https://github.com/fmazmz/java-notes-mcp-demo-6/issues/3)
- #4 Database Schema Design (https://github.com/fmazmz/java-notes-mcp-demo-6/issues/4)
- #5 Set Up Project Infrastructure (https://github.com/fmazmz/java-notes-mcp-demo-6/issues/5)
- #6 RESTful API Implementation (https://github.com/fmazmz/java-notes-mcp-demo-6/issues/6)
- #7 JWT Authentication and Authorization Integration (https://github.com/fmazmz/java-notes-mcp-demo-6/issues/7)
- #8 Automated Unit and Integration Testing (https://github.com/fmazmz/java-notes-mcp-demo-6/issues/8)
- #9 API Security and OWASP Hardening (https://github.com/fmazmz/java-notes-mcp-demo-6/issues/9)
- #10 Prepare Release Artifacts and Deployment Plan (https://github.com/fmazmz/java-notes-mcp-demo-6/issues/10)
- #11 Conduct Formal User Acceptance Testing (https://github.com/fmazmz/java-notes-mcp-demo-6/issues/11)
- #12 Production Deployment and Verification (https://github.com/fmazmz/java-notes-mcp-demo-6/issues/12)
- #13 Ongoing Monitoring and Issue Response Plan (https://github.com/fmazmz/java-notes-mcp-demo-6/issues/13)

## Agent Instruction Files
- Architect: /home/whiterose/code/github-agent/data/agent-instructions/20260505180519-739c436a-architect.md
- Planner: /home/whiterose/code/github-agent/data/agent-instructions/20260505180519-d0233508-planner.md
- Implementer: /home/whiterose/code/github-agent/data/agent-instructions/20260505180519-2aefcc3a-implementer.md
- QA/Release: /home/whiterose/code/github-agent/data/agent-instructions/20260505180519-0d49b332-qa-release.md

## Reliability Guardrails
- Prefer deterministic solutions over clever optimizations.
- Add telemetry for critical flows and failure paths.
- Include rollback plan for risky changes.
- Keep each PR scoped to one issue when possible.
- Never lose continuity: handoff state must be written to `docs/context-log.md`.

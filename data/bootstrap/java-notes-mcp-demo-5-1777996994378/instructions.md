# Agent Execution Instructions

## Context
- Repository: fmazmz/java-notes-mcp-demo-5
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
- #1 Define Business Requirements (https://github.com/fmazmz/java-notes-mcp-demo-5/issues/1)
- #2 Model Domain Architecture (https://github.com/fmazmz/java-notes-mcp-demo-5/issues/2)
- #3 Design API Specification (https://github.com/fmazmz/java-notes-mcp-demo-5/issues/3)
- #4 Select Technology Stack and Tools (https://github.com/fmazmz/java-notes-mcp-demo-5/issues/4)
- #5 Provision Development and Integration Environments (https://github.com/fmazmz/java-notes-mcp-demo-5/issues/5)
- #6 Implement JWT Authentication and Authorization (https://github.com/fmazmz/java-notes-mcp-demo-5/issues/6)
- #7 Develop Invoice REST Endpoints (https://github.com/fmazmz/java-notes-mcp-demo-5/issues/7)
- #8 Integrate Persistence Layer (https://github.com/fmazmz/java-notes-mcp-demo-5/issues/8)
- #9 Automate API and Security Testing (https://github.com/fmazmz/java-notes-mcp-demo-5/issues/9)
- #10 Conduct Performance and Scalability Testing (https://github.com/fmazmz/java-notes-mcp-demo-5/issues/10)
- #11 Prepare Release Build and Deployment Scripts (https://github.com/fmazmz/java-notes-mcp-demo-5/issues/11)
- #12 Publish and Review Documentation (https://github.com/fmazmz/java-notes-mcp-demo-5/issues/12)
- #13 Implement Application Monitoring and Logging (https://github.com/fmazmz/java-notes-mcp-demo-5/issues/13)
- #14 Establish Support and Incident Response Procedures (https://github.com/fmazmz/java-notes-mcp-demo-5/issues/14)

## Agent Instruction Files
- Architect: /home/whiterose/code/github-agent/data/agent-instructions/20260505180314-08307659-architect.md
- Planner: /home/whiterose/code/github-agent/data/agent-instructions/20260505180314-8395402a-planner.md
- Implementer: /home/whiterose/code/github-agent/data/agent-instructions/20260505180314-ab1a1113-implementer.md
- QA/Release: /home/whiterose/code/github-agent/data/agent-instructions/20260505180314-f9381578-qa-release.md

## Reliability Guardrails
- Prefer deterministic solutions over clever optimizations.
- Add telemetry for critical flows and failure paths.
- Include rollback plan for risky changes.
- Keep each PR scoped to one issue when possible.
- Never lose continuity: handoff state must be written to `docs/context-log.md`.

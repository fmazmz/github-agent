# Agent Execution Instructions

## Context
- Repository: fmazmz/java-notes-mcp-demo-4
- Prompt: Build a production ready Java Spring Boot notes app with REST API and JWT auth

## Mission
Deliver this project in safe, reviewable slices while preserving architecture quality, test coverage, and operational readiness.

## Operating Procedure
1. Read this file and `plan.md` before starting any issue.
2. Pick one issue in dependency order (lowest blocking risk first).
3. Define acceptance criteria and implementation notes in issue comments.
4. Implement with tests and open a draft PR linked to the issue.
5. Request review from QA/Review agent and resolve findings.
6. Merge only after checks pass and rollout notes are documented.

## Issue Queue
- #1 Define Project Vision and Success Metrics (https://github.com/fmazmz/java-notes-mcp-demo-4/issues/1)
- #2 Gather and Analyze Functional/Nonfunctional Requirements (https://github.com/fmazmz/java-notes-mcp-demo-4/issues/2)
- #3 Architect Secure, Reliable Microservice API Structure (https://github.com/fmazmz/java-notes-mcp-demo-4/issues/3)
- #4 Select Platform Stack and DevOps Tooling (https://github.com/fmazmz/java-notes-mcp-demo-4/issues/4)
- #5 Provision and Configure Development, Test, and Production Environments (https://github.com/fmazmz/java-notes-mcp-demo-4/issues/5)
- #6 Develop Authenticated Notes REST API (https://github.com/fmazmz/java-notes-mcp-demo-4/issues/6)
- #7 Implement JWT Authentication and Authorization (https://github.com/fmazmz/java-notes-mcp-demo-4/issues/7)
- #8 Establish Centralized Error Handling and Logging (https://github.com/fmazmz/java-notes-mcp-demo-4/issues/8)
- #9 Automate Unit, Integration, and Security Testing (https://github.com/fmazmz/java-notes-mcp-demo-4/issues/9)
- #10 Establish Continuous Integration and Delivery Pipeline (https://github.com/fmazmz/java-notes-mcp-demo-4/issues/10)
- #11 Conduct Final User Acceptance Testing and Documentation Review (https://github.com/fmazmz/java-notes-mcp-demo-4/issues/11)
- #12 Monitor, Log and Respond to Production System Events (https://github.com/fmazmz/java-notes-mcp-demo-4/issues/12)
- #13 Plan and Execute Security Reviews and Patch Management (https://github.com/fmazmz/java-notes-mcp-demo-4/issues/13)

## Agent Instruction Files
- Architect: /home/whiterose/code/github-agent/data/agent-instructions/20260505180016-da19969f-architect.md
- Planner: /home/whiterose/code/github-agent/data/agent-instructions/20260505180016-d4d0cb49-planner.md
- Implementer: /home/whiterose/code/github-agent/data/agent-instructions/20260505180016-e7113609-implementer.md
- QA/Release: /home/whiterose/code/github-agent/data/agent-instructions/20260505180016-6bbd35aa-qa-release.md

## Reliability Guardrails
- Prefer deterministic solutions over clever optimizations.
- Add telemetry for critical flows and failure paths.
- Include rollback plan for risky changes.
- Keep each PR scoped to one issue when possible.

---
name: rdd-semantic-check
description: Semantically review implementation and changes against this repository's .rdd goals, requirements, and ADRs. Use when asked to check RDD alignment, traceability, or semantic consistency.
---

# RDD semantic check

Assess whether the implementation and relevant changes are consistent with the intent documented in this repository's `.rdd/` artifacts. This is an evidence-based semantic review, not a deterministic validator and not a substitute for structural checks.

## Review procedure

1. Read `.rdd/MODEL.md` for the artifact rules and `.rdd/README.md` for the index. Identify the goals, requirements, and ADRs relevant to the requested scope. Follow their links and read the referenced artifacts.
2. Determine the review scope from the user's request. For a change review, inspect the diff and the surrounding implementation and tests needed to understand the change. For a repository-wide check, inspect the implementations covered by the relevant artifacts.
3. Compare the implementation and observed behavior with the artifacts:
   - Does the implementation serve the intent of its goals?
   - Are applicable functional requirements implemented and supported by tests or other evidence?
   - Are applicable non-functional constraints and relevant ADRs respected?
   - Are there contradictions, omissions, or implementation behavior that undermines a requirement?
   - Does the evidence recorded for each acceptance criterion actually demonstrate that criterion? Has a `Review` record gone stale since the revision it names?
   - Did an approved artifact change meaning without returning to `Proposed`?
   - Where code-to-artifact links exist, do they accurately describe the implementation? Do not assume such links exist if they have not been established.
4. Ground every finding in specific evidence. Cite the artifact ID and relevant file path and line(s), test, or observed behavior. Explain the mismatch and its consequence. Do not report unsupported speculation as a defect.
5. Distinguish confirmed mismatches from uncertainty or missing evidence. If behavior cannot be determined from the inspected scope, say what remains unverified rather than treating it as a confirmed failure.
6. Report the scope reviewed, findings ordered by impact, and any material limitations. List relevant artifacts that are still `Proposed`, open questions, and unverified criteria: findings against a `Proposed` artifact may mean the artifact is wrong, not the implementation. If no mismatch is found, say so without implying that correctness has been proven.

## Boundaries

- Do not treat the existence of a link as proof that the implementation satisfies the linked artifact.
- Do not treat a missing or broken reference as a semantic conclusion; flag it as a structural validation concern separately.
- Do not invent requirements or silently resolve ambiguity in an artifact. Explain ambiguity when it affects the review.
- Semantic judgments are AI-assisted and non-deterministic. State uncertainty where appropriate; this skill cannot guarantee completeness or correctness.
- Do not modify files as part of the review unless the user separately asks for changes.

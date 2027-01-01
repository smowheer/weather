# The RDD model

This is the single definition of the RDD artifact format. Other guidance links
here instead of restating it. `rdd-checker` enforces the rules marked
**(checked)**; the rest rely on people and reviewers.

## Principles

- People own intent. An AI may draft any artifact, but only a person approves it.
- Unknowns are written down, not hidden in confident wording.
- A claim that something works names the evidence for one specific criterion.

## Artifacts

| Artifact | Answers | Location and ID |
| --- | --- | --- |
| Goal | Why, and for whom? | `.rdd/goals/G-0001-name.md` |
| Requirement | What must be true? | `.rdd/requirements/REQ-0001-name.md` |
| ADR | Which significant choice did we make, and why? | `.rdd/adrs/ADR-0001-name.md` |

Each file holds one artifact, directly inside its directory **(checked)**. Its
first heading starts with its ID, such as `# REQ-0001: Save an item`
**(checked)**. Sections are second-level headings.

| Section | Goal | Requirement | ADR |
| --- | --- | --- | --- |
| `## Status` | Required **(checked)** | Required **(checked)** | Required **(checked)** |
| `## Success criteria` | Expected | – | – |
| `## Acceptance criteria` | – | Required **(checked)** | – |
| `## Verification` | – | Required **(checked)** | – |
| `## Context`, `## Decision`, `## Consequences`, `## Alternatives considered` | – | – | Expected |
| `## Open questions`, `## Assumptions`, `## Out of scope` | Optional | Optional | Optional |

Functional requirements describe behavior; non-functional requirements set
constraints or qualities. Both use the same format. The distinction helps when
looking for gaps, and is not recorded as a field because no rule depends on it.

## Status

The `## Status` section holds exactly one of these **(checked)**:

| Status | Meaning |
| --- | --- |
| `Proposed` | Drafted by a person or an AI. Nobody has confirmed it. |
| `Approved by <name> on <YYYY-MM-DD>` | A person confirmed this text. ADRs use `Accepted by` instead. |
| `Superseded by <link>` | Replaced by the linked artifact of the same type. |
| `Dropped: <reason>` | No longer wanted. |

- An AI records an approval only after the named person has explicitly approved
  that artifact. A request to build something is not approval of the wording an
  AI wrote for it.
- Changing the meaning of an approved artifact returns it to `Proposed`. Fixing
  a typo, a link, or a verification record does not.
- Work may start on a `Proposed` artifact when the request is clear. Say so when
  reporting the work, so that the person knows what still needs approval.

The checker sees the form of an approval, not whether it was really given.
Reviewing changes to `.rdd/` is what protects it.

## Open questions

List anything unresolved that could change the artifact under
`## Open questions`. An approved or accepted artifact has none **(checked)**:
answer each question, or move it to the artifact it really belongs to. Record a
belief you are relying on under `## Assumptions`, and a deliberate exclusion
under `## Out of scope`.

## Acceptance criteria

Each requirement lists one or more criteria as `- AC-1: <observable result>`.
IDs are unique within the requirement **(checked)**. Write each criterion so
that one piece of evidence can settle it; split it if part could pass while
another part fails.

Refer to a criterion from elsewhere as `REQ-0001 AC-1`.

## Verification

Every criterion has at least one record under `## Verification` **(checked)**,
in one of these forms:

```markdown
- AC-1: Test `saves_an_item` in [reading list tests](../../tests/list.rs)
- AC-2: Review in [privacy review](../../docs/privacy.md) on 2026-01-31 at `4f2a91c`
- AC-3: Unverified: no load test exists yet.
```

- **Test** names an automated check and the file that contains it. The name must
  appear in that file **(checked)**. No result is written down, because the
  current result comes from running the test.
- **Review** links to a written record of a manual check, with its date and the
  revision that was examined **(checked)**. It goes stale when the relevant
  behavior changes after that revision; repeat it or mark the criterion
  unverified.
- **Unverified** gives the reason, including a known failure. It cannot be
  combined with other evidence for the same criterion **(checked)**.

Evidence is a non-empty file outside the artifact directories **(checked)**. A
requirement is verified when all of its criteria have evidence and the tests
pass. That is worked out from the records, never written as a status.

The checker cannot tell whether a test really demonstrates its criterion. That
is for semantic review.

## Relationships

- A requirement links to at least one goal, before its `## Verification`
  section, and that goal links back **(checked)**.
- A goal may exist before it has requirements.
- An ADR links to at least one goal or requirement that it serves **(checked)**.
- Relationships are relative Markdown links. Link to content; do not copy it.
- Every artifact is linked from the index in `.rdd/README.md` **(checked)**.

## Change

- IDs are permanent. Never reuse or renumber an ID that has been merged. If two
  branches choose the same ID, the one that merges second takes a new number.
- Edit an artifact when its intent is being refined. When it is replaced by
  something different, or split, create new artifacts and mark the old one
  `Superseded by`, or `Dropped` when there is no single successor.
- Keep superseded and dropped artifacts for their history. They no longer need
  criteria or verification.
- When a criterion changes, review its verification record in the same change.

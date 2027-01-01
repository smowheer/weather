# The RDD development loop

The user asks in plain words. The AI keeps the artifacts, the code, and the
evidence in step. [MODEL.md](MODEL.md) defines the artifact format.

## Start

If the project has no goal yet, help the user state one: who benefits, and what
changes for them. Draft it as `Proposed` and ask about anything you would
otherwise have to guess.

In an existing project, do not describe the whole codebase in requirements.
Record the goal, then add requirements for the parts you change.

## For each request

### 1. Find what it affects

Read the [index](README.md) and the goals, requirements, and ADRs that concern
the request. Classify it:

| Request | What to do with the artifacts |
| --- | --- |
| New or changed behavior, or a new constraint | Add or update a requirement |
| A fix that restores what a requirement already says | Keep the wording; add a test for the missed case |
| Refactoring, formatting, or an implementation detail | Usually nothing |
| A significant technical choice with lasting trade-offs | Add an ADR |
| It contradicts an approved goal or requirement | Point out the conflict and ask before building |

### 2. Update the requirement first

Write criteria that a test or a person can settle. Changing the meaning of an
approved artifact returns it to `Proposed`. Put unresolved points under
`## Open questions`.

Show the user the changed wording itself, not just a link, and ask for
approval. If the request is clear, continue building while you wait. If a guess
would be costly to undo, wait for the answer.

### 3. Build it in the same pull request

Implement against the criteria and add a test for each one where possible. Then
update its verification record in the requirement.

Some criteria need a person, such as how something looks or feels on a device.
Leave them `Unverified:` and tell the user exactly what to look at. When they
confirm, add a dated entry to `docs/rdd-reviews.md` saying who checked what, on
which device or setup, and with what result. Point a `Review` record to it.

### 4. Check

Run the project's own tests and:

```sh
sh .rdd/check.sh
```

The same check runs automatically on pull requests. Never weaken a criterion, a
test, or a record just to make a check pass.

### 5. Report

Tell the user what changed, and list what needs them: artifacts still
`Proposed`, open questions, and unverified criteria. This prints the list for
the whole project:

```sh
sh .rdd/check.sh --status
```

## From time to time

The checks find broken structure. They cannot find a claim that is well formed
but no longer true. A fresh review with the `rdd-semantic-check` skill
(`.claude/skills/rdd-semantic-check/SKILL.md`) compares the artifacts with the
real project.

Suggest a review before a major release, or when the last whole-project review
in `docs/rdd-reviews.md` is more than a month old or missing. Record its date,
the revision, the scope, and the findings there.

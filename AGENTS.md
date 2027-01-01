<!-- rdd-begin: installed by rdd-metamodel; edit outside this block -->
## Requirements-Driven Development

This project's goals and requirements live in `.rdd/`. They apply to every
change, whether or not the user mentions them. Before changing behavior, read
`.rdd/README.md`, the artifacts it links that concern the change, and
`.rdd/WORKFLOW.md`. Then:

1. **Requirement first.** If the request adds or changes behavior or a project
   constraint, update or add the requirement before the code, with acceptance
   criteria that can be checked. `.rdd/MODEL.md` defines the format.
2. **People approve intent.** Everything you draft is `Proposed`. Show the user
   the new wording and ask for approval. Record an approval only after they
   explicitly approve that artifact. Never approve your own text.
3. **Build in the same pull request,** with a test for each criterion where
   possible. What only a person can judge stays `Unverified:` until they
   confirm it.
4. **Check before you finish.** Run the project's tests and
   `sh .rdd/check.sh`, and fix what fails.
5. **Report** what is still `Proposed`, open questions, and unverified criteria.

Ask when intent or an important constraint is unclear. Do not turn
implementation details into requirements, and do not invent goals.
<!-- rdd-end -->

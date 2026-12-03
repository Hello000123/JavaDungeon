# DeepSeek PR review

The reviewer publishes an **AI review** check on the exact PR head commit. Its
Details page contains the result, findings with file/line references, and suggested
regression tests. It uses `deepseek-flash` with thinking enabled. It does not merge
PRs, submit a formal GitHub approval, run the game's tests, or modify code.

## Set up

1. Add a **repository Actions secret** named `DEEPSEEK_API_KEY` at
   [New repository secret](https://github.com/Hello000123/JavaDungeon/settings/secrets/actions/new).
   Paste the DeepSeek API key in **Secret**, not in a file, PR, or chat.
2. Merge the reviewed implementation into `main`. The privileged workflow always
   uses the trusted default-branch code; it cannot review its own installation PR.
3. Open/update a PR: review starts after its **Java CI** run completes. Or select
   **Actions → DeepSeek PR review → Run workflow**,
   use branch **main**, and enter the open PR number. This also reruns review after
   adding the secret or after a maintainer approves a human-review case.
4. During the pilot, keep existing human approvals and the required
   **Java build and tests** check. Compare AI findings with human reviews.
5. Once satisfied, require **AI review** from **GitHub Actions**, alongside
   **Java build and tests**, in the `main` branch rule. Require branches to be up
   to date before merging. You may then remove the blanket human-approval
   requirement for routine PRs. Protected changes still need a human via this
   reviewer's policy. This implementation does not change repository rules itself.

Adding the secret alone does not trigger a review. Missing/invalid keys, exhausted
quota, network errors, malformed output, and incomplete responses never pass.
The account needs API credit; each routine review sends code to DeepSeek and may
incur usage charges. Small reviews use one model request; larger reviews use up to
12 detail requests plus one synthesis request. There are no automatic retries or
automatic fix loops. Cancellation leaves any unfinished check non-passing.

## Outcomes

| Outcome | Check | Next step |
| --- | --- | --- |
| Pass | Success | Merge only after the other required checks pass. |
| Changes needed | Failure | Fix the concrete findings and push; review runs again. |
| Human review needed | Failure | Ask a different maintainer to review the current commit. |
| Review unavailable | Failure | Resolve configuration/API errors and rerun. |
| Human approved (AI did not approve) | Success | A qualifying maintainer explicitly accepted the current change. |

Human review is mandatory for `.github/`, `scripts/`, build configuration,
run-history implementation, `GameController`, `BattleController`, `RoomFactory`,
course requirements, and deletion/replacement of existing test code. This is a
conservative policy: even a small edit in these areas may need a human. The model
can also escalate major gameplay changes, uncertain behavior, or missing context.
Unsupported binary assets, linked/executable files, oversized changes, and branches behind
`main` are not automatically approved.

For a legitimate exception or a false positive, a different human with write,
maintain, or admin access must submit an **Approve** review for the current PR
head commit. Start its body with:

```text
AI-REVIEW-OVERRIDE: I checked the triggering scenario and verified the regression test.
```

The explanation after the prefix must contain at least 20 characters. Then rerun
the workflow from Actions on `main`. The check records who accepted the change.
The author's own approval, bot reviews, stale/dismissed approvals, and approvals
without that explicit explanation do not qualify. Outstanding changes-requested
reviews prevent an override. An override does not bypass Java CI or any GitHub
branch rule. API/configuration failures require repair rather than an override.

Approval submission alone does not rerun this workflow. A new commit invalidates
the override. Review results also verify that head and base are unchanged before
publishing success. Keep GitHub's up-to-date branch rule enabled so a later merge
to `main` cannot leave an old passing review sufficient for merging.

## Review input and limits

The review covers the full text diff, all current Java production/test sources,
changed supported text files (`.java`, `.md`, `.txt`, `.svg`), deleted-file contents,
and the base branch's README, detailed game rules, and course requirements. SVG
diagrams are reviewed as source text, not rendered or executed. PR descriptions/
comments are not used as instructions. Repository content is explicitly treated
as untrusted data. Credentials are only HTTP authorization headers, never model input.

### Automatic batching: one PR, one check

Small reviews still use a single request. If the diff exceeds 100 KB, a current
text file exceeds 100 KB, or the serialized input exceeds 600 KB, the reviewer
automatically divides the work into numbered sections. No branches or replacement
PRs are created, and authors do not have to split ordinary large PRs manually.

Sections preserve every text character, including long/minified lines and Unicode,
with original character offsets and starting line numbers. The planner groups
about 160 KB of sections per batch and adds up to 120 KB of related context,
favoring the same file, game rules, referenced classes and the same package. All
source context is also assigned to mandatory sections across the batches, so
unselected supplemental context is not silently dropped from the overall review.
Every request remains below 600 KB of serialized input. The complete plan and
request budgets are checked before any model call.

Each response must acknowledge every assigned section ID and file exactly once.
After multiple batches, a final request reconciles their reports for cross-file
issues. The code combines findings conservatively: a later pass cannot erase an
earlier blocking finding or request for human review. A failed request, missing
section, malformed/truncated answer, or failed synthesis never produces approval.
One `AI review` check reports the batch/section counts and combined findings.

Batching reduces context pressure; it does not guarantee the AI understands every
dependency. The final synthesis sees batch reports, not all source at once. Material
uncertainty still needs human review. Larger reviews cost more API calls and may
take longer; the workflow allows 45 minutes for the bounded sequence.

Game WAV files under `card-game/src/main/java/edu/project/cardgame/audio/` or
`card-game/src/main/resources/edu/project/cardgame/audio/` have a separate **32 MiB
per-file limit** (33,554,432 bytes). The reviewer sends their paths, change status,
old/new byte sizes and Git blob IDs to the model, including deleted audio. It does
not send audio bytes or pretend to listen to them. The AI checks references and
integration using the Java source; the separate packaged-resource CI tests check
required WAV readability in supported builds. Audio quality still needs listening.
Only regular, non-executable WAV files in these directories qualify. Other binary
types still require human review. Audio changes count toward the 300-file limit,
and the model must include every audio path in its review coverage.

Safety caps remain: 300 changed files, 2 MB per text file, 8 MB of serialized
snapshot input, and 12 detail batches (plus synthesis). These prevent runaway
memory use, API spending and execution time. A PR beyond those caps needs manual
review; it is never partially approved. MB/KB here use decimal bytes; the WAV
limit uses MiB. Model output must be complete JSON, acknowledge all assigned
coverage, use valid file/line locations, and have a verdict consistent with its
findings. These checks validate the response format; they cannot prove that the
model understood every line or found every bug. Prompt injection and inaccurate
model judgments remain reasons to retain human review for consequential changes.

## Trust boundary and maintenance

`workflow_run` runs the default-branch workflow after Java CI completes. This avoids
GitHub's default restriction on `pull_request_target` without disabling that policy.
The triggering workflow ID and commit are checked, and the PR is resolved from
GitHub's commit metadata (including when a fork's event contains no PR list).
An outdated CI event cannot create a passing review for a newer commit.
No artifacts or caches from the untrusted CI run are downloaded or executed.
Checkout has credentials disabled. The reviewer fetches PR Git objects and reads blobs/diffs; it never
checks out or executes PR code, installs its dependencies, or gives the model
tools. The review token has read access to contents/PRs and write access to checks;
it has no contents-write permission. The separate ordinary Java CI runs code
without the DeepSeek secret.

Review feedback appears in the check report, not as a formal approving review or
a stream of PR comments. Do not grant the model an API key with repository-write
permissions. Users with repository administration or workflow-writing access
still control the surrounding GitHub configuration; this is not protection
against a malicious repository administrator.

Run the offline tests (no key or network calls required):

```text
python -I -m unittest discover -s .github/ai-review -p 'test_*.py' -v
```

They are included in the required `Java build and tests` aggregate. They test
response validation, coverage declarations, protected paths, overrides, stale
commits, missing credentials, failure handling, and real Git snapshot collection.
Batching tests also cover lossless Unicode/minified text sections, large SVG diffs,
exact section coverage, request budgets, failed later requests/synthesis, and
preservation of blocking findings and human-review reasons across batches.

References: [DeepSeek JSON output](https://api-docs.deepseek.com/guides/json_mode/),
[DeepSeek Chat Completions](https://api-docs.deepseek.com/api/create-chat-completion/),
[GitHub workflow_run](https://docs.github.com/en/actions/reference/workflows-and-actions/events-that-trigger-workflows#workflow_run),
[GitHub check runs](https://docs.github.com/en/rest/checks/runs).

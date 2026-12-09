# Library feedback

Proposals for the skill library, written by the `library-feedback` skill. They are applied in the
skill library repository; processed entries are marked there. Do not edit the library from here.

## 2026-12-08 – Suppress intended reference equality locally, never globally

- **Status:** applied in java-workflow 1.1.0 (generalized to all static analysis checks, baseline section D)
- **Target:** baseline section D (Code conventions (Java))
- **Kind:** new rule
- **Observed:** In this project (Error Prone + NullAway at error level), intended identity comparisons
  (`==` on the same instance) trigger Error Prone's `ReferenceEquality` check. The user decided they are
  marked locally at the method with a reason, never by turning the check off in the build
  configuration. The baseline has no rule on how to handle static analysis warnings for intended code.
- **Proposal:**
  > - **Intended reference equality** (`==` on purpose, because the same instance is meant, not an
  >   equal one): annotate the smallest enclosing method with `@SuppressWarnings("ReferenceEquality")`
  >   and a comment giving the reason. Never disable the check globally in the build configuration,
  >   because it catches real bugs everywhere else.
- **Why generic:** Every Java project with Error Prone hits this check; a global switch-off hides
  accidental `==` on value objects in all other places, while a local, justified suppression keeps
  the check effective and documents the intent.
- **Bridge rule in this project:** none (user decision)

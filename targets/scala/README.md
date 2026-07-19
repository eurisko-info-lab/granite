# targets/scala

This is the primary target for **SDS/Core** (PROMPT.md SS18).

Unlike a typical "code generation" target, this isn't generated output sitting
next to a separate hand-written implementation: the `kernel/`, `repo/`,
`sharing/`, and `examples/sds/` modules at the repo root *are* the Scala
projection of GRANITE's object language, DL, judgments, and interpreters --
hand-written directly in this prototype in the shape a real GRANITE kernel
would eventually generate them from the meta/grammar language definitions.

See `docs/architecture.md` for how the modules fit together and
`docs/sds-studio.md` for the primary-target mapping (SDS/Core -> Scala,
SDS/UI -> WebAssembly).

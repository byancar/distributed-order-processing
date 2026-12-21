# Verification strategy

Proposed test layers follow the risk. JUnit 5 and Mockito cover transitions and invalid quantities. [Integration fixtures](integration-testing.md) exercise persistence and messaging. [Concurrency tests](concurrency-testing.md) verify invariants. Run [smoke checks](smoke-testing.md) before [load experiments](load-testing.md).

No application tests have run. Documentation validation is available independently.

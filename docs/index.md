# Distributed Order Processing

Two customers order the last unit in a warehouse. Only one order can reserve it. Now imagine the carrier accepts that shipment but the response disappears. Releasing the stock could sell the same item twice.

This proposed system follows both failures from [order acceptance](contracts/rest-api.md) to [dispatch](architecture/saga-orchestration.md).

- [Run the documentation](development/getting-started.md)
- [Explore service boundaries](architecture/service-boundaries.md)
- [Follow the architecture](architecture/system-overview.md)
- [Investigate failures](reliability/failure-recovery.md)
- [Review the testing strategy](testing/testing-strategy.md)

Only the documentation environment is implemented. All service behavior and performance budgets are design proposals.

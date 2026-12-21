# Smoke test

Plan one k6 virtual user for one minute against a seeded warehouse and simulated carrier. Check readiness, submit an order, repeat its key and verify the same ID. Poll for dispatch with a deadline. Confirm one reservation and one carrier reference through test fixtures. Submit an unavailable SKU and expect REJECTED. Fail on unexpected status, duplicate effects or timeout.

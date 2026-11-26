# AI Evaluation Results (Honest Baseline)

- **Date**: 2026-11-26
- **Models**:
  - Chat: `qwen2.5:1.5b` (Ollama local)
  - Embeddings: `nomic-embed-text` (768 dimensions, Ollama local)
- **Hardware**: Windows laptop, 8 GB RAM (CPU inference)

## Observed Live Smoke Measurements
- **Classification (`qwen2.5:1.5b`)**: Verified on `Payment API HTTP 500 after deployment` -> valid JSON (`PENDING`, `priority=P1`, `fallback=false`).
- **Semantic Search (`nomic-embed-text` + `pgvector`)**: Query `"checkout fails with internal server error after release"` retrieved `INC-DEMO-001` (`"Payment API returning HTTP 500 after deployment"`) with cosine similarity `0.6555`.
- **RAG Resolution Assist (`nomic-embed-text` + `qwen2.5:1.5b`)**: Retrieved `payment-api-runbook.md` with similarity `0.8845`, `insufficientContext=false`, `citations=1`, `recommendedSteps=1`.

## Benchmark Datasets Prepared for Student Manual Scoring
- [classification_eval_30.json](file:///c:/Users/Raghav%20Bajpai/PROJECT-MAJOR-NISH/docs/eval/classification_eval_30.json) — 30 labelled incidents (pending full manual accuracy run & human label review).
- [retrieval_eval_15.json](file:///c:/Users/Raghav%20Bajpai/PROJECT-MAJOR-NISH/docs/eval/retrieval_eval_15.json) — 15 retrieval queries with expected source files (pending full Recall@5 / MRR run).
- [rag_eval_10.json](file:///c:/Users/Raghav%20Bajpai/PROJECT-MAJOR-NISH/docs/eval/rag_eval_10.json) — 10 RAG cases including insufficient-context and prompt-injection cases (pending manual faithfulness scoring).

> **Note**: Per project integrity rules, no accuracy percentages are claimed until the full 30/15/10 evaluation sets are executed and manually scored by the student.

-- Phase 9: Human approval fields for reusing resolved incidents as trusted knowledge
ALTER TABLE incidents
    ADD COLUMN resolution_approval_status VARCHAR(20) CHECK (resolution_approval_status IN ('PENDING', 'APPROVED', 'REJECTED')),
    ADD COLUMN resolution_reviewed_by_id UUID REFERENCES users(id) ON DELETE SET NULL,
    ADD COLUMN resolution_reviewed_at TIMESTAMPTZ,
    ADD COLUMN resolution_review_notes TEXT;

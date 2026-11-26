-- Prototype SLA policies for development (values in minutes)
INSERT INTO sla_policies (priority, response_minutes, resolution_minutes)
VALUES
    ('P1', 15, 120),
    ('P2', 30, 240),
    ('P3', 120, 480),
    ('P4', 240, 1440)
ON CONFLICT (priority) DO NOTHING;

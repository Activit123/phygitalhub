-- Cereri de schimbare a abonamentului: patronul firmei cere, echipa platformei aprobă.
-- Tabelul aparține platformei (ca `tenants`), deci nu are RLS: adminul vede cererile tuturor firmelor,
-- iar endpoint-urile firmei filtrează explicit după tenant_id.
CREATE TABLE plan_change_requests (
    id                UUID PRIMARY KEY,
    tenant_id         UUID         NOT NULL REFERENCES tenants (id) ON DELETE CASCADE,
    current_plan      VARCHAR(20)  NOT NULL,
    requested_plan    VARCHAR(20)  NOT NULL,
    requested_modules VARCHAR(400) NOT NULL,
    note              VARCHAR(500),
    status            VARCHAR(20)  NOT NULL,
    requested_by      UUID REFERENCES users (id) ON DELETE SET NULL,
    decided_by        UUID REFERENCES users (id) ON DELETE SET NULL,
    decision_note     VARCHAR(500),
    created_at        TIMESTAMP WITH TIME ZONE NOT NULL,
    decided_at        TIMESTAMP WITH TIME ZONE,
    CONSTRAINT ck_plan_request_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'CANCELLED'))
);
CREATE INDEX idx_plan_requests_tenant ON plan_change_requests (tenant_id, created_at);
CREATE INDEX idx_plan_requests_status ON plan_change_requests (status, created_at);

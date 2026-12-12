-- Plasă de siguranță sub @TenantId: chiar și un SQL scris greșit nu poate citi sau scrie
-- rândurile altei firme. Aplicația setează app.tenant_id la fiecare conexiune (TenantAwareDataSource).
-- Fără tenant setat, NULLIF(...) dă NULL și nicio linie nu se potrivește.
-- Atenție: un superuser PostgreSQL ocolește RLS; aplicația trebuie să ruleze cu un utilizator obișnuit.

ALTER TABLE locations ENABLE ROW LEVEL SECURITY;
ALTER TABLE locations FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON locations
    USING (tenant_id = NULLIF(current_setting('app.tenant_id', true), '')::uuid)
    WITH CHECK (tenant_id = NULLIF(current_setting('app.tenant_id', true), '')::uuid);

ALTER TABLE tenant_memberships ENABLE ROW LEVEL SECURITY;
ALTER TABLE tenant_memberships FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON tenant_memberships
    USING (tenant_id = NULLIF(current_setting('app.tenant_id', true), '')::uuid)
    WITH CHECK (tenant_id = NULLIF(current_setting('app.tenant_id', true), '')::uuid);

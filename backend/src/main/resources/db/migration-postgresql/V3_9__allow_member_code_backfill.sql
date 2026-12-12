-- V4 completează member_code pentru membrii existenți cu un UPDATE fără tenant setat.
-- Cu FORCE ROW LEVEL SECURITY, UPDATE-ul ar vedea 0 rânduri, iar SET NOT NULL ar eșua.
-- Ridicăm FORCE doar pe durata lui V4 (migrarea rulează ca proprietar al tabelei); V4_1 îl pune la loc.
ALTER TABLE tenant_memberships NO FORCE ROW LEVEL SECURITY;

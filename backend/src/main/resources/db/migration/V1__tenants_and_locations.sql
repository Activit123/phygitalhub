-- Tenanții (firmele client B2B). Tabel al platformei, fără tenant_id.
CREATE TABLE tenants (
    id              UUID PRIMARY KEY,
    slug            VARCHAR(63)  NOT NULL UNIQUE,
    name            VARCHAR(200) NOT NULL,
    status          VARCHAR(20)  NOT NULL,
    plan            VARCHAR(20)  NOT NULL,
    app_name        VARCHAR(100),
    logo_url        VARCHAR(500),
    primary_color   VARCHAR(7),
    secondary_color VARCHAR(7),
    created_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at      TIMESTAMP WITH TIME ZONE NOT NULL
);

-- Modulele activate per tenant (determină și nivelul abonamentului).
CREATE TABLE tenant_modules (
    tenant_id UUID        NOT NULL REFERENCES tenants (id) ON DELETE CASCADE,
    module    VARCHAR(40) NOT NULL,
    PRIMARY KEY (tenant_id, module)
);

-- Prima entitate izolată pe tenant. Regula pentru orice tabel de business: coloană tenant_id + index.
CREATE TABLE locations (
    id         UUID PRIMARY KEY,
    tenant_id  UUID         NOT NULL REFERENCES tenants (id),
    name       VARCHAR(200) NOT NULL,
    address    VARCHAR(500),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_locations_tenant ON locations (tenant_id);

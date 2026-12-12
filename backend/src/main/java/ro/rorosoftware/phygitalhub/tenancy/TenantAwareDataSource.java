package ro.rorosoftware.phygitalhub.tenancy;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import javax.sql.DataSource;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.datasource.DelegatingDataSource;

/**
 * La fiecare conexiune luată din pool setează {@code app.tenant_id} (folosit de politicile Row-Level Security)
 * la tenantul cererii curente, sau gol dacă nu există. Conexiunea se ia la începutul tranzacției, după ce
 * {@link TenantResolverFilter} a stabilit tenantul.
 */
public class TenantAwareDataSource extends DelegatingDataSource {

    private static final Logger log = LoggerFactory.getLogger(TenantAwareDataSource.class);
    private volatile boolean superuserChecked;

    public TenantAwareDataSource(DataSource target) {
        super(target);
    }

    @Override
    public Connection getConnection() throws SQLException {
        return prepare(super.getConnection());
    }

    @Override
    public Connection getConnection(String username, String password) throws SQLException {
        return prepare(super.getConnection(username, password));
    }

    private Connection prepare(Connection connection) throws SQLException {
        String tenant = TenantContext.get().map(Object::toString).orElse("");
        try (PreparedStatement st = connection.prepareStatement("SELECT set_config('app.tenant_id', ?, false)")) {
            st.setString(1, tenant);
            st.execute();
        } catch (SQLException e) {
            connection.close();
            throw e;
        }
        if (!superuserChecked) {
            warnIfSuperuser(connection);
        }
        return connection;
    }

    private void warnIfSuperuser(Connection connection) throws SQLException {
        superuserChecked = true;
        try (PreparedStatement st = connection.prepareStatement(
                "SELECT rolsuper OR rolbypassrls FROM pg_roles WHERE rolname = current_user");
             ResultSet rs = st.executeQuery()) {
            if (rs.next() && rs.getBoolean(1)) {
                log.warn("Utilizatorul bazei de date este superuser sau BYPASSRLS: Row-Level Security nu se aplică. "
                        + "Folosește un utilizator dedicat aplicației (vezi docs/deploy.md).");
            }
        }
    }
}

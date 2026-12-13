package com.querycoach.repository;

import com.querycoach.dto.QueryResultResponse;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Time;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

/**
 * Executes validated SELECT queries against the read-only PostgreSQL DataSource.
 */
@Repository
public class QueryRepository {

    private final JdbcTemplate readOnlyJdbcTemplate;
    private final int maxRows;

    public QueryRepository(
            @Qualifier("readOnlyJdbcTemplate") JdbcTemplate readOnlyJdbcTemplate,
            @Value("${app.query.max-rows:100}") int maxRows) {
        this.readOnlyJdbcTemplate = readOnlyJdbcTemplate;
        this.maxRows = maxRows;
    }

    public QueryResultResponse executeReadOnlyQuery(String validatedSql) {
        return readOnlyJdbcTemplate.query(validatedSql, (ResultSet rs) -> extractResults(validatedSql, rs));
    }

    private QueryResultResponse extractResults(String sql, ResultSet rs) throws SQLException {
        ResultSetMetaData metaData = rs.getMetaData();
        int columnCount = metaData.getColumnCount();

        List<String> columns = new ArrayList<>(columnCount);
        for (int i = 1; i <= columnCount; i++) {
            columns.add(metaData.getColumnLabel(i));
        }

        List<List<Object>> rows = new ArrayList<>();
        boolean truncated = false;

        while (rs.next()) {
            if (rows.size() >= maxRows) {
                truncated = true;
                break;
            }
            List<Object> row = new ArrayList<>(columnCount);
            for (int i = 1; i <= columnCount; i++) {
                row.add(formatCellValue(rs.getObject(i)));
            }
            rows.add(row);
        }

        return new QueryResultResponse(sql, columns, rows, rows.size(), truncated);
    }

    private Object formatCellValue(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Date sqlDate) {
            return sqlDate.toLocalDate().toString();
        }
        if (value instanceof Timestamp sqlTimestamp) {
            return sqlTimestamp.toLocalDateTime().toString();
        }
        if (value instanceof Time sqlTime) {
            return sqlTime.toLocalTime().toString();
        }
        return value;
    }
}

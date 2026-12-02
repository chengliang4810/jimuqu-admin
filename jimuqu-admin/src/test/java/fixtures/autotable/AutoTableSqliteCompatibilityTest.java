package fixtures.autotable;

import com.jimuqu.common.mybatis.autotable.AutoTableConfig;

import org.dromara.autotable.annotation.AutoColumn;
import org.dromara.autotable.annotation.AutoTable;
import org.dromara.autotable.annotation.Index;
import org.dromara.autotable.annotation.enums.IndexTypeEnum;
import org.dromara.autotable.core.AutoTableBootstrap;
import org.dromara.autotable.core.AutoTableGlobalConfig;
import org.dromara.autotable.core.RunMode;
import org.dromara.autotable.core.config.PropertyConfig;
import org.dromara.autotable.core.dynamicds.DataSourceManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.sqlite.SQLiteDataSource;

import java.nio.file.Path;
import java.sql.Connection;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 使用临时 SQLite 文件验证 AutoTable 建表、升级已有表及重复启动的兼容性。 */
class AutoTableSqliteCompatibilityTest {

    /** 由 JUnit 隔离并清理的数据库目录。 */
    @TempDir
    Path directory;

    /** 增加带默认值的列时保留已有数据及唯一索引，重复执行不再产生 DDL。 */
    @Test
    void migratesAnExistingTableWithoutLosingDataAndRemainsIdempotent() throws Exception {
        SQLiteDataSource dataSource = new SQLiteDataSource();
        dataSource.setUrl("jdbc:sqlite:" + directory.resolve("upgrade.db"));
        try {
            migrate(dataSource, OriginalEntity.class);
            try (Connection connection = dataSource.getConnection(); var statement = connection.createStatement()) {
                statement.executeUpdate("INSERT INTO dependency_upgrade_probe(id, name) VALUES(1, 'preserved')");
            }

            migrate(dataSource, ExtendedEntity.class);
            int schemaVersion;
            try (Connection connection = dataSource.getConnection(); var statement = connection.createStatement()) {
                try (var rows = statement.executeQuery("SELECT id, name, enabled FROM dependency_upgrade_probe")) {
                    assertTrue(rows.next());
                    assertEquals(1L, rows.getLong("id"));
                    assertEquals("preserved", rows.getString("name"));
                    assertEquals(1, rows.getInt("enabled"));
                }
                try (var indexes = statement.executeQuery("SELECT count(*) FROM sqlite_master WHERE type='index' AND name='idx_uk_dependency_upgrade_name'")) {
                    assertTrue(indexes.next());
                    assertEquals(1, indexes.getInt(1));
                }
                try (var version = statement.executeQuery("PRAGMA schema_version")) {
                    assertTrue(version.next());
                    schemaVersion = version.getInt(1);
                }
            }

            migrate(dataSource, ExtendedEntity.class);
            try (Connection connection = dataSource.getConnection(); var statement = connection.createStatement();
                 var version = statement.executeQuery("PRAGMA schema_version")) {
                assertTrue(version.next());
                assertEquals(schemaVersion, version.getInt(1), "无模型变化时不应再次执行 DDL");
            }
        } finally {
            DataSourceManager.cleanDataSource();
            AutoTableGlobalConfig.clear();
        }
    }

    /** 使用项目的元数据适配与注解查找规则运行独立 AutoTable 迁移。 */
    private void migrate(SQLiteDataSource dataSource, Class<?> model) {
        AutoTableGlobalConfig.clear();
        PropertyConfig properties = new PropertyConfig();
        properties.setEnable(true);
        properties.setShowBanner(false);
        properties.setMode(RunMode.update);
        properties.setIndexPrefix("idx_");
        properties.setModelClass(new Class<?>[]{model});
        properties.setAutoBuildDatabase(false);
        properties.getRecordSql().setEnable(false);
        properties.getInitData().setEnable(false);
        AutoTableGlobalConfig config = AutoTableGlobalConfig.instance();
        config.setAutoTableProperties(properties);
        AutoTableConfig project = new AutoTableConfig();
        config.setAutoTableMetadataAdapter(project.autoTableMetadataAdapter());
        config.setAutoTableAnnotationFinder(project.autoTableAnnotationFinder());
        DataSourceManager.setDataSource(dataSource);
        AutoTableBootstrap.start();
    }

    /** 升级前的测试实体。 */
    @AutoTable("dependency_upgrade_probe")
    static class OriginalEntity {
        /** 主键。 */
        @AutoColumn(notNull = true)
        private Long id;
        /** 带唯一索引的名称。 */
        @AutoColumn(length = 100, notNull = true)
        @Index(name = "uk_dependency_upgrade_name", type = IndexTypeEnum.UNIQUE)
        private String name;
    }

    /** 增加默认启用状态的测试实体。 */
    @AutoTable("dependency_upgrade_probe")
    static class ExtendedEntity {
        /** 主键。 */
        @AutoColumn(notNull = true)
        private Long id;
        /** 保持不变的名称与唯一索引。 */
        @AutoColumn(length = 100, notNull = true)
        @Index(name = "uk_dependency_upgrade_name", type = IndexTypeEnum.UNIQUE)
        private String name;
        /** 新增列为已有记录填充默认值。 */
        @AutoColumn(notNull = true, defaultValue = "1")
        private Integer enabled;
    }
}

package com.jimuqu.system.domain;

import com.jimuqu.system.domain.vo.SysDictDataVo;
import com.jimuqu.system.domain.vo.SysDictDataVoToSysDictDataMapperImpl;
import io.github.linpeilie.Converter;
import org.dromara.solonplugins.mapstruct.plus.MapStructPlusConfiguration;
import org.junit.jupiter.api.Test;
import org.noear.solon.core.AppContext;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

/** 验证新处理器生成的映射器能被 Solon 插件发现并用于实际对象转换。 */
class MapstructRuntimeCompatibilityTest {

    /** 验证实体、列表、反向转换和更新已有对象的契约保持一致。 */
    @Test
    void generatedMappersWorkWithTheSolonConverterFactory() {
        AppContext context = new AppContext();
        context.wrapAndPut(SysDictDataToSysDictDataVoMapperImpl.class,
                new SysDictDataToSysDictDataVoMapperImpl());
        context.wrapAndPut(SysDictDataVoToSysDictDataMapperImpl.class,
                new SysDictDataVoToSysDictDataMapperImpl());
        MapStructPlusConfiguration configuration = new MapStructPlusConfiguration();
        Converter converter = configuration.converter(configuration.converterFactory(context));
        SysDictData source = new SysDictData().setId(42L).setDictLabel("启用").setDictValue("1");

        SysDictDataVo value = converter.convert(source, SysDictDataVo.class);
        assertEquals(42L, value.getId());
        assertEquals("启用", value.getDictLabel());
        assertEquals("1", converter.convert(List.of(source), SysDictDataVo.class).getFirst().getDictValue());
        assertEquals(42L, converter.convert(value, SysDictData.class).getId());

        SysDictDataVo existing = new SysDictDataVo().setDictLabel("旧值");
        assertSame(existing, converter.convert(source, existing));
        assertEquals("启用", existing.getDictLabel());
    }
}

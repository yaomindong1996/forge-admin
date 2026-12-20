package com.mdframe.forge.employee.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.mdframe.forge.employee.dto.EmployeeQuery;
import com.mdframe.forge.employee.entity.Employee;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 员工信息表Mapper接口
 * 
 * @author Forge Generator
 * @date 2026-04-26 19:08:42
 */
@Mapper
public interface EmployeeMapper extends BaseMapper<Employee> {

    List<Employee> selectScoped(Page<Employee> page, @Param("query") EmployeeQuery query,
                                @Param("tenantId") Long tenantId);
}

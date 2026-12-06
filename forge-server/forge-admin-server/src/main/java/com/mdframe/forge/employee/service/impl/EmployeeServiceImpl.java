package com.mdframe.forge.employee.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.mdframe.forge.employee.dto.EmployeeDTO;
import com.mdframe.forge.employee.dto.EmployeeQuery;
import com.mdframe.forge.employee.entity.Employee;
import com.mdframe.forge.employee.mapper.EmployeeMapper;
import com.mdframe.forge.employee.service.IEmployeeService;
import com.mdframe.forge.starter.core.domain.PageQuery;
import com.mdframe.forge.starter.core.exception.BusinessException;
import com.mdframe.forge.starter.core.session.SessionHelper;
import com.mdframe.forge.starter.trans.annotation.DictTranslate;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;

/**
 * 员工信息表Service实现类
 * 
 * @author Forge Generator
 * @date 2026-04-26 19:08:42
 */
@Service
@RequiredArgsConstructor
public class EmployeeServiceImpl extends ServiceImpl<EmployeeMapper, Employee> implements IEmployeeService {

    private static final int MAX_EXPORT_ROWS = 10000;

    private final EmployeeMapper employeeMapper;

    @Override
    @DictTranslate
    public Page<Employee> selectEmployeePage(PageQuery pageQuery, EmployeeQuery query) {
        Page<Employee> page = pageQuery.toPage();
        return page.setRecords(employeeMapper.selectScoped(page, query, SessionHelper.getTenantId()));
    }

    @Override
    @DictTranslate
    public List<Employee> selectEmployeeList(EmployeeQuery query) {
        return employeeMapper.selectScoped(null, query, SessionHelper.getTenantId());
    }

    @Override
    @DictTranslate
    public List<Employee> selectEmployeeExportRows(EmployeeQuery query) {
        List<Employee> records = employeeMapper.selectScoped(new Page<>(1, MAX_EXPORT_ROWS + 1, false),
                query, SessionHelper.getTenantId());
        if (records.size() > MAX_EXPORT_ROWS) {
            throw new BusinessException("导出最多支持 " + MAX_EXPORT_ROWS + " 条员工记录，请缩小查询范围");
        }
        return records;
    }

    @Override
    public Employee selectEmployeeById(Long id) {
        if (id == null) {
            return null;
        }
        EmployeeQuery query = new EmployeeQuery();
        query.setId(id);
        return employeeMapper.selectScoped(null, query, SessionHelper.getTenantId()).stream().findFirst().orElse(null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean insertEmployee(EmployeeDTO dto) {
        Employee employee = new Employee();
        BeanUtil.copyProperties(dto, employee);
        employee.setTenantId(SessionHelper.getTenantId());
        return employeeMapper.insert(employee) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateEmployee(EmployeeDTO dto) {
        requireVisibleEmployee(dto.getId());
        Employee employee = new Employee();
        BeanUtil.copyProperties(dto, employee);
        employee.setTenantId(SessionHelper.getTenantId());
        return employeeMapper.updateById(employee) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteEmployeeById(Long id) {
        requireVisibleEmployee(id);
        return employeeMapper.deleteById(id) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteEmployeeByIds(Long[] ids) {
        Arrays.stream(ids).distinct().forEach(this::requireVisibleEmployee);
        return employeeMapper.deleteBatchIds(Arrays.asList(ids)) > 0;
    }

    private void requireVisibleEmployee(Long id) {
        if (selectEmployeeById(id) == null) {
            throw new BusinessException("员工不存在或不在当前数据范围内");
        }
    }
}

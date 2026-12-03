package com.lc.base.dept;

public record DeptRow(Long id, Long parentId, String code, String name, String leader, Integer sort) {
}
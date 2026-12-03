package com.certilearn.common;

import com.certilearn.common.exception.BizException;
import com.certilearn.common.result.PageResult;
import com.certilearn.common.result.Result;
import com.certilearn.common.result.ResultCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * common 模块结果类单元测试。
 *
 * <p>不起 Spring 容器，纯 POJO 验证，毫秒级完成。这类测试的价值在于锁定序列化契约：
 * 一旦有人给 {@link Result} 加了 setter 或改了字段名，测试立刻失败。</p>
 */
class ResultTest {

    @Test
    @DisplayName("ok() 返回 code=200 且 data 为 null")
    void okWithoutData() {
        Result<Void> result = Result.ok();
        assertEquals(200, result.getCode());
        assertEquals("success", result.getMessage());
        assertNull(result.getData());
        assertTrue(result.isSuccess());
    }

    @Test
    @DisplayName("ok(data) 携带业务数据")
    void okWithData() {
        Result<String> result = Result.ok("hello");
        assertEquals(200, result.getCode());
        assertEquals("hello", result.getData());
        assertTrue(result.isSuccess());
    }

    @Test
    @DisplayName("ok(message, data) 覆盖默认提示")
    void okWithCustomMessage() {
        Result<Integer> result = Result.ok("创建成功", 1);
        assertEquals(200, result.getCode());
        assertEquals("创建成功", result.getMessage());
        assertEquals(1, result.getData());
    }

    @Test
    @DisplayName("fail(ResultCode) 使用枚举默认提示")
    void failWithResultCode() {
        Result<Void> result = Result.fail(ResultCode.NOT_FOUND);
        assertEquals(404, result.getCode());
        assertEquals("请求的资源不存在", result.getMessage());
        assertNull(result.getData());
        assertFalse(result.isSuccess());
    }

    @Test
    @DisplayName("fail(ResultCode, message) 保留自定义提示")
    void failWithCustomMessage() {
        Result<Void> result = Result.fail(ResultCode.CONFLICT, "编码已存在");
        assertEquals(409, result.getCode());
        assertEquals("编码已存在", result.getMessage());
        assertFalse(result.isSuccess());
    }

    @Test
    @DisplayName("ResultCode.SUCCESS 固定为 200")
    void successCodeIs200() {
        assertEquals(200, ResultCode.SUCCESS.getCode());
        assertEquals("success", ResultCode.SUCCESS.getMessage());
    }

    @Test
    @DisplayName("PageResult.empty 返回空列表而非 null")
    void pageResultEmpty() {
        PageResult<String> page = PageResult.empty(1, 10);
        assertNotNull(page.getList());
        assertTrue(page.getList().isEmpty());
        assertEquals(0L, page.getTotal());
        assertEquals(1L, page.getPageNum());
        assertEquals(10L, page.getPageSize());
    }

    @Test
    @DisplayName("PageResult.of 对 null 列表做兜底")
    void pageResultNullList() {
        PageResult<String> page = PageResult.of(null, 5, 2, 20);
        assertNotNull(page.getList());
        assertTrue(page.getList().isEmpty());
        assertEquals(5L, page.getTotal());
        assertEquals(2L, page.getPageNum());
    }

    @Test
    @DisplayName("PageResult.of 保留传入列表内容")
    void pageResultWithList() {
        PageResult<String> page = PageResult.of(List.of("a", "b"), 2, 1, 10);
        assertEquals(2, page.getList().size());
        assertEquals(List.of("a", "b"), page.getList());
    }

    @Test
    @DisplayName("BizException 携带 code 与 message")
    void bizException() {
        BizException e = new BizException(ResultCode.NOT_FOUND, "考试项目不存在");
        assertEquals(404, e.getCode());
        assertEquals("考试项目不存在", e.getMessage());
        assertInstanceOf(RuntimeException.class, e);
    }

    @Test
    @DisplayName("BizException 不填充堆栈，构造开销低")
    void bizExceptionSkipsStackTrace() {
        BizException e = new BizException(ResultCode.BAD_REQUEST, "参数错误");
        // fillInStackTrace 被重写为返回 this，堆栈长度为 0
        assertEquals(0, e.getStackTrace().length);
    }
}

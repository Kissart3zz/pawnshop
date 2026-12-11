package com.example.pawnshop.exception;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.TransactionException;
import org.springframework.validation.BindException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@ControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log =
            LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(Exception.class)
    public ModelAndView handle(Exception e) {
        HttpStatus status;
        String message;

        if (e instanceof AccessDeniedException) {
            status = HttpStatus.FORBIDDEN;
            message = "У вас недостаточно прав доступа.";

        } else if (e instanceof NoResourceFoundException) {
            status = HttpStatus.NOT_FOUND;
            message = "Страница или файл не найдены.";

        } else if (e instanceof MaxUploadSizeExceededException) {
            status = HttpStatus.PAYLOAD_TOO_LARGE;
            message = "Превышен допустимый размер загрузки. "
                    + "Выберите фотографию меньшего размера.";

        } else if (e instanceof MultipartException) {
            status = HttpStatus.BAD_REQUEST;
            message = "Не удалось загрузить файл. Выберите его заново.";

        } else if (e instanceof MethodArgumentTypeMismatchException
                || e instanceof MissingServletRequestParameterException
                || e instanceof BindException) {
            status = HttpStatus.BAD_REQUEST;
            message = "Проверьте обязательные поля, номера записей, "
                    + "формат чисел, дат и выбранную роль.";

        } else if (e instanceof HttpRequestMethodNotSupportedException) {
            status = HttpStatus.METHOD_NOT_ALLOWED;
            message = "Используйте кнопки и формы приложения "
                    + "для выполнения этого действия.";

        } else if (e instanceof IllegalArgumentException) {
            status = HttpStatus.BAD_REQUEST;
            message = e.getMessage() == null || e.getMessage().isBlank()
                    ? "Проверьте введённые данные."
                    : e.getMessage();

        } else if (e instanceof OptimisticLockingFailureException) {
            status = HttpStatus.CONFLICT;
            message = "Запись уже изменена или удалена. "
                    + "Откройте список заново.";

        } else if (e instanceof DataIntegrityViolationException) {
            status = HttpStatus.CONFLICT;
            message = "Данные нарушают ограничения базы. "
                    + "Проверьте длину полей и отсутствие повторов.";

        } else if (e instanceof DataAccessException
                || e instanceof TransactionException) {
            status = HttpStatus.SERVICE_UNAVAILABLE;
            message = "Ошибка работы с базой данных. Попробуйте позже.";

        } else {
            status = HttpStatus.INTERNAL_SERVER_ERROR;
            message = "Произошла непредвиденная ошибка. "
                    + "Если она повторяется, обратитесь к администратору.";
        }

        if (status.is5xxServerError()) {
            log.error("Ошибка обработки запроса", e);
        } else if (e instanceof DataIntegrityViolationException) {
            log.warn("Нарушение ограничений базы данных", e);
        }

        ModelAndView page = new ModelAndView("error");
        page.setStatus(status);
        page.addObject("message", message);
        return page;
    }
}
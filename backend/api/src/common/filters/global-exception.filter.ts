import {
  ArgumentsHost,
  Catch,
  ExceptionFilter,
  HttpException,
  HttpStatus,
} from '@nestjs/common';
import { Request, Response } from 'express';
import { StructuredLogger } from '../logging/structured-logger.service';

@Catch()
export class GlobalHttpExceptionFilter implements ExceptionFilter {
  constructor(private readonly logger: StructuredLogger) {}

  catch(exception: unknown, host: ArgumentsHost): void {
    const ctx = host.switchToHttp();
    const response = ctx.getResponse<Response>();
    const request = ctx.getRequest<Request>();

    const isHttpException = exception instanceof HttpException;
    const statusCode = isHttpException
      ? exception.getStatus()
      : HttpStatus.INTERNAL_SERVER_ERROR;

    const rawResponse = isHttpException ? exception.getResponse() : null;
    const message = this.extractMessage(rawResponse, isHttpException);
    const errorName =
      typeof rawResponse === 'object' &&
      rawResponse !== null &&
      'error' in rawResponse &&
      typeof (rawResponse as { error?: unknown }).error === 'string'
        ? (rawResponse as { error: string }).error
        : HttpStatus[statusCode] ?? 'Internal Server Error';

    const payload = {
      success: false,
      statusCode,
      error: errorName,
      message,
      ...(typeof rawResponse === 'object' &&
      rawResponse !== null &&
      'checks' in rawResponse
        ? { details: rawResponse }
        : {}),
      path: request.originalUrl ?? request.url,
      timestamp: new Date().toISOString(),
    };

    if (statusCode >= HttpStatus.INTERNAL_SERVER_ERROR) {
      this.logger.error(
        {
          method: request.method,
          path: payload.path,
          statusCode,
          message,
        },
        exception instanceof Error ? exception.stack : undefined,
        GlobalHttpExceptionFilter.name,
      );
    }

    response.status(statusCode).json(payload);
  }

  private extractMessage(
    rawResponse: string | object | null,
    isHttpException: boolean,
  ): string | string[] {
    if (!isHttpException || rawResponse === null) {
      return 'An unexpected internal error occurred';
    }
    if (typeof rawResponse === 'string') {
      return rawResponse;
    }
    if ('message' in rawResponse) {
      const msg = (rawResponse as { message?: unknown }).message;
      if (typeof msg === 'string' || Array.isArray(msg)) {
        return msg as string | string[];
      }
    }
    return 'Request failed';
  }
}

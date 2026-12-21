import {
  CanActivate,
  ExecutionContext,
  HttpException,
  HttpStatus,
  Injectable,
} from '@nestjs/common';
import { ConfigService } from '@nestjs/config';
import { NodeEnvironment } from '../../config/env.validation';

interface RateWindow {
  count: number;
  resetAtMs: number;
}

@Injectable()
export class RateLimitGuard implements CanActivate {
  private readonly windows = new Map<string, RateWindow>();
  private readonly windowMs = 60_000;

  constructor(private readonly configService: ConfigService) {}

  canActivate(context: ExecutionContext): boolean {
    if (this.configService.get<NodeEnvironment>('NODE_ENV') === NodeEnvironment.Test) {
      return true;
    }

    const request = context.switchToHttp().getRequest<{
      ip?: string;
      path?: string;
      url?: string;
      headers?: Record<string, string | string[] | undefined>;
    }>();

    const path = request.path ?? request.url ?? '';
    if (path.startsWith('/api/v1/health')) {
      return true;
    }

    const forwardedFor = request.headers?.['x-forwarded-for'];
    const clientIp =
      (Array.isArray(forwardedFor) ? forwardedFor[0] : forwardedFor?.split(',')[0])?.trim() ||
      request.ip ||
      'unknown';

    const isSensitiveRoute =
      path.includes('/auth/login') ||
      path.includes('/auth/forgot-password') ||
      path.includes('/public/applications') ||
      path.includes('/grand-master/master-assignments');

    const defaultMax = this.configService.get<number>('RATE_LIMIT_MAX_PER_MINUTE') ?? 120;
    const limit = isSensitiveRoute ? Math.min(defaultMax, 30) : defaultMax;
    const key = `${clientIp}:${isSensitiveRoute ? 'sensitive' : 'general'}`;
    const now = Date.now();

    const current = this.windows.get(key);
    if (!current || current.resetAtMs <= now) {
      this.windows.set(key, { count: 1, resetAtMs: now + this.windowMs });
      if (this.windows.size > 5_000) {
        this.evictExpired(now);
      }
      return true;
    }

    if (current.count >= limit) {
      throw new HttpException(
        'Too many requests. Please wait a minute before trying again.',
        HttpStatus.TOO_MANY_REQUESTS,
      );
    }

    current.count += 1;
    return true;
  }

  private evictExpired(now: number): void {
    for (const [k, v] of this.windows.entries()) {
      if (v.resetAtMs <= now) {
        this.windows.delete(k);
      }
    }
  }
}

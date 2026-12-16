import { Injectable } from '@nestjs/common';
import { ConfigService } from '@nestjs/config';

/**
 * Auth module boundary placeholder for Supabase Auth JWT validation
 * and backend-enforced RBAC + Senior scoped permission checks.
 * Intentionally does not provide mock/fake authentication.
 */
@Injectable()
export class AuthService {
  constructor(private readonly configService: ConfigService) {}

  isSupabaseConfigured(): boolean {
    return Boolean(this.configService.get<string>('SUPABASE_URL'));
  }
}

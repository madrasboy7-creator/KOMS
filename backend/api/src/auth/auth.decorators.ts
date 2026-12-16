import { createParamDecorator, ExecutionContext, SetMetadata } from '@nestjs/common';
import { AuthUserSession } from './auth.dto';
import { PortalRole } from './portal-role.enum';

export const IS_PUBLIC_KEY = 'isPublic';
export const PORTAL_ROLES_KEY = 'portalRoles';

export const Public = () => SetMetadata(IS_PUBLIC_KEY, true);
export const Portals = (...roles: PortalRole[]) => SetMetadata(PORTAL_ROLES_KEY, roles);

export interface AuthenticatedRequest {
  headers: Record<string, string | string[] | undefined>;
  user?: AuthUserSession;
  accessToken?: string;
}

export const CurrentUser = createParamDecorator(
  (_data: unknown, ctx: ExecutionContext): AuthUserSession | undefined => {
    const request = ctx.switchToHttp().getRequest<AuthenticatedRequest>();
    return request.user;
  },
);

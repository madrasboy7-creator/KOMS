import { SetMetadata } from '@nestjs/common';
import { PortalRole } from './portal-role.enum';

export const IS_PUBLIC_KEY = 'isPublic';
export const PORTAL_ROLES_KEY = 'portalRoles';

export const Public = () => SetMetadata(IS_PUBLIC_KEY, true);
export const Portals = (...roles: PortalRole[]) => SetMetadata(PORTAL_ROLES_KEY, roles);

import { NodeEnvironment, validateEnvironment } from './env.validation';

describe('validateEnvironment', () => {
  it('applies defaults when optional environment variables are omitted', () => {
    const validated = validateEnvironment({});

    expect(validated.NODE_ENV).toBe(NodeEnvironment.Development);
    expect(validated.PORT).toBe(3000);
    expect(validated.DATABASE_URL).toBeUndefined();
  });

  it('rejects invalid PORT values', () => {
    expect(() => validateEnvironment({ PORT: 'not-a-number' })).toThrow(
      /Invalid environment configuration/,
    );
    expect(() => validateEnvironment({ PORT: '70000' })).toThrow(
      /Invalid environment configuration/,
    );
  });

  it('rejects malformed DATABASE_URL values', () => {
    expect(() => validateEnvironment({ DATABASE_URL: 'mysql://localhost:3306/db' })).toThrow(
      /DATABASE_URL must be a valid PostgreSQL connection string/,
    );
  });

  it('accepts valid PostgreSQL and Supabase URLs', () => {
    const validated = validateEnvironment({
      NODE_ENV: 'staging',
      PORT: '4000',
      DATABASE_URL: 'postgresql://user:pass@localhost:5432/koms',
      SUPABASE_URL: 'https://example.supabase.co',
    });

    expect(validated.NODE_ENV).toBe(NodeEnvironment.Staging);
    expect(validated.PORT).toBe(4000);
    expect(validated.DATABASE_URL).toBe('postgresql://user:pass@localhost:5432/koms');
    expect(validated.SUPABASE_URL).toBe('https://example.supabase.co');
  });
});

import { describe, expect, it } from 'vitest';
import { loginSchema, profileSchema, registerSchema } from '@/lib/validation/auth';

const validRegistration = {
  displayName: 'Maya Chen',
  username: 'maya_chen',
  email: 'maya@example.com',
  password: 'Str0ng!Passphrase',
  confirmPassword: 'Str0ng!Passphrase',
  acceptTerms: true,
};

describe('loginSchema', () => {
  it('accepts an email or username with a password', () => {
    const result = loginSchema.safeParse({ identifier: 'maya', password: 'secret', rememberMe: true });
    expect(result.success).toBe(true);
  });

  it('requires an identifier', () => {
    const result = loginSchema.safeParse({ identifier: '   ', password: 'secret', rememberMe: true });
    expect(result.success).toBe(false);
    if (!result.success) {
      expect(result.error.issues[0]?.message).toBe('Enter your email or username.');
    }
  });
});

describe('registerSchema', () => {
  it('accepts a valid registration', () => {
    expect(registerSchema.safeParse(validRegistration).success).toBe(true);
  });

  it('rejects mismatched passwords', () => {
    const result = registerSchema.safeParse({
      ...validRegistration,
      confirmPassword: 'SomethingElse1',
    });
    expect(result.success).toBe(false);
    if (!result.success) {
      expect(result.error.issues.some((issue) => issue.path[0] === 'confirmPassword')).toBe(true);
    }
  });

  it('rejects unsupported username characters and missing terms', () => {
    const result = registerSchema.safeParse({
      ...validRegistration,
      username: 'maya-chen',
      acceptTerms: false,
    });
    expect(result.success).toBe(false);
    if (!result.success) {
      const fields = result.error.issues.map((issue) => issue.path[0]);
      expect(fields).toContain('username');
      expect(fields).toContain('acceptTerms');
    }
  });
});

describe('profileSchema', () => {
  it('enforces the bio length limit', () => {
    const result = profileSchema.safeParse({
      displayName: 'Maya Chen',
      username: 'maya',
      email: 'maya@example.com',
      bio: 'x'.repeat(281),
      timezone: 'UTC',
    });
    expect(result.success).toBe(false);
  });
});

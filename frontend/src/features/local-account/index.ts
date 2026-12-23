export { loginWithPassword, signup, trySignup } from './api/localAccount'
export {
  isValidLoginId,
  isValidPassword,
  LOGIN_ID_HINT,
  PASSWORD_RULES,
  passwordRuleResults,
} from './lib/credentialRules'
export { default as SignupForm } from './ui/SignupForm.vue'
export type { SignupResult } from './model/types'

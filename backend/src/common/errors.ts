import { HttpException } from '@nestjs/common';
import { ErrorResponseDto } from './dto/error.response.dto';
import { FieldErrorResponseDto } from './dto/field-error.response.dto';

/**
 * Catalogue of API errors. The `message` texts of the registration, login and announcement
 * flows are the literal texts from the SRS (sections 3.2.1, 3.2.2, 3.2.4 - 3.2.7); the web
 * client translates them by `code`.
 */
export const ERR = {
  VALIDATION_FAILED: {
    status: 400,
    message: 'Please correct the highlighted fields.',
  },
  BAD_REQUEST: { status: 400, message: 'The request is invalid.' },
  UNAUTHORIZED: { status: 401, message: 'Please log in to continue.' },
  FORBIDDEN: {
    status: 403,
    message: 'You do not have permission to perform this action.',
  },
  NOT_FOUND: { status: 404, message: 'The requested resource was not found.' },
  PAYLOAD_TOO_LARGE: { status: 413, message: 'The request is too large.' },
  RATE_LIMITED: {
    status: 429,
    message: 'Too many requests. Please try again later.',
  },
  INTERNAL_ERROR: {
    status: 500,
    message: 'Something went wrong. Please try again later.',
  },
  ORIGIN_NOT_ALLOWED: {
    status: 403,
    message: 'The request origin is not allowed.',
  },

  // 3.2.1 Registration
  EMAIL_TAKEN: {
    status: 409,
    message:
      'An account with this email already exists. Log in or restore your password.',
  },
  LINK_INVALID: { status: 400, message: 'This link is no longer valid.' },

  // 3.2.2 Login and logout
  INVALID_CREDENTIALS: { status: 401, message: 'Invalid email or password.' },
  TOO_MANY_ATTEMPTS: {
    status: 429,
    message: 'Too many attempts. Try again in 15 minutes.',
  },
  EMAIL_NOT_VERIFIED: {
    status: 403,
    message: 'Please confirm your email first.',
  },
  ACCOUNT_BLOCKED: { status: 403, message: 'Your account is blocked.' },

  // 3.2.4 - 3.2.7 Announcements
  ROLE_NOT_ALLOWED: {
    status: 403,
    message: 'Only Persons in Need and Volunteers can publish announcements.',
  },
  EMAIL_NOT_VERIFIED_PUBLISH: {
    status: 403,
    message: 'Confirm your email to publish announcements.',
  },
  ACTIVE_LIMIT_REACHED: {
    status: 409,
    message:
      'You already have 10 active announcements. Close the ones you no longer need.',
  },
  ADDRESS_NOT_FOUND: {
    status: 422,
    message: 'Address not found. Please pick the place on the map.',
  },
  GEOCODER_UNAVAILABLE: {
    status: 503,
    message:
      'Address search is temporarily unavailable. Please pick the place on the map.',
  },
  PHOTO_INVALID: {
    status: 400,
    message: 'Use JPEG, PNG or WebP files up to 10 MB.',
  },
  PHOTO_LIMIT: { status: 409, message: 'You can attach up to 5 photos.' },
  PHOTO_NOT_FOUND: { status: 404, message: 'The photo was not found.' },
  NOT_AUTHOR: {
    status: 403,
    message: 'You do not have permission to change this announcement.',
  },
  ANNOUNCEMENT_UNAVAILABLE: {
    status: 404,
    message: 'This announcement is no longer available.',
  },
  EDIT_IN_PROGRESS: {
    status: 409,
    message: 'You cannot edit an announcement while help is in progress.',
  },
  NOT_EDITABLE: {
    status: 409,
    message: 'Only active announcements can be edited.',
  },
  CLOSE_NOT_ALLOWED: {
    status: 409,
    message: 'Only active announcements can be closed.',
  },
  DELETE_IN_PROGRESS: {
    status: 409,
    message: 'You cannot delete an announcement while help is in progress.',
  },
  DELETE_NOT_ALLOWED: {
    status: 409,
    message: 'This announcement cannot be deleted in its current status.',
  },
  EXTEND_NOT_ALLOWED: {
    status: 409,
    message: 'Only active announcements can be extended.',
  },
  REPUBLISH_NOT_ALLOWED: {
    status: 409,
    message: 'Only a closed announcement can be published again.',
  },
  REPUBLISH_EXPIRED: {
    status: 409,
    message:
      'The 30-day period for publishing this announcement again has ended.',
  },
  FILE_LINK_INVALID: {
    status: 403,
    message: 'This link is invalid or has expired.',
  },
  // SRS 3.2.3 password recovery
  RESET_LINK_INVALID: {
    status: 400,
    message: 'This link is invalid or has expired. Request a new one.',
  },
  // SRS 3.2.12 / 3.2.15 profiles
  USER_NOT_FOUND: { status: 404, message: 'User not found.' },
  PROFILE_BLOCKED: { status: 403, message: 'This account is blocked.' },
  NEW_EMAIL_TAKEN: { status: 409, message: 'This email is already taken.' },
  AVATAR_INVALID: {
    status: 400,
    message: 'Use a JPEG, PNG or WebP image up to 5 MB.',
  },
  // SRS 3.2.22.5 self-service account deletion
  PASSWORD_INCORRECT: {
    status: 400,
    message: 'The password is incorrect.',
  },
  // SRS 3.2.14 reviews
  REVIEW_NOT_ALLOWED: {
    status: 403,
    message: 'You cannot leave a review for this request.',
  },
  REVIEW_EXISTS: {
    status: 409,
    message: 'You have already left a review for this request.',
  },
  REVIEW_PERIOD_ENDED: {
    status: 422,
    message: 'The review period for this request has ended.',
  },
  REVIEW_TEXT_FORBIDDEN: {
    status: 422,
    message: 'Please change the text of your review.',
  },
  REVIEW_EDIT_EXPIRED: {
    status: 422,
    message: 'A review can only be edited within 24 hours.',
  },
  REVIEW_NOT_FOUND: { status: 404, message: 'The review was not found.' },
  HELP_NOT_ALLOWED: {
    status: 403,
    message: 'You cannot perform this help action.',
  },
  HELP_REQUEST_UNAVAILABLE: {
    status: 409,
    message: 'This help request is no longer active. Refresh the page.',
  },
  HELP_ALREADY_RESPONDED: {
    status: 409,
    message: 'A response for this request and volunteer already exists.',
  },
  HELP_RESPONSE_NOT_FOUND: {
    status: 404,
    message: 'This response is not available.',
  },
  HELP_ACTION_UNAVAILABLE: {
    status: 409,
    message: 'This action is no longer available. Refresh the page.',
  },
  // SRS 3.2.25 - 3.2.27 gatherings
  GATHERING_UNAVAILABLE: {
    status: 404,
    message: 'This gathering is no longer available.',
  },
  GATHERING_NOT_AUTHOR: {
    status: 403,
    message: 'You do not have permission to change this gathering.',
  },
  GATHERING_ROLE_NOT_ALLOWED: {
    status: 403,
    message: 'Only Persons in Need and Volunteers can create gatherings.',
  },
  GATHERING_LIMIT_REACHED: {
    status: 409,
    message: 'You already have 10 active gatherings.',
  },
  GATHERING_ACTION_UNAVAILABLE: {
    status: 409,
    message: 'This action is no longer available. Refresh the page.',
  },
  PAYMENT_UNAVAILABLE: {
    status: 503,
    message: 'Card payments are currently unavailable.',
  },
  PAYMENT_OWN_GATHERING: {
    status: 403,
    message: 'You cannot donate to your own gathering.',
  },
  PAYMENT_NOT_FOUND: { status: 404, message: 'This payment was not found.' },
  WEBHOOK_SIGNATURE_INVALID: {
    status: 401,
    message: 'The webhook signature is invalid.',
  },
  // SRS 3.2.16 chat
  CHAT_UNAVAILABLE: {
    status: 503,
    message: 'The chat is temporarily unavailable.',
  },
  CHAT_BLOCKED: {
    status: 403,
    message: 'You cannot write to this user.',
  },
  CHAT_NOT_ALLOWED: {
    status: 403,
    message: 'You cannot open this chat.',
  },
  // SRS 3.2.21 complaints and moderation
  COMPLAINT_DUPLICATE: {
    status: 409,
    message: 'You have already reported this. Administrators will review it.',
  },
  COMPLAINT_TARGET_UNAVAILABLE: {
    status: 404,
    message: 'This object is no longer available.',
  },
  COMPLAINT_OWN_TARGET: {
    status: 400,
    message: 'You cannot report your own content.',
  },
  MODERATION_LOCKED: {
    status: 409,
    message: 'Another administrator is reviewing this item.',
  },
  MODERATION_ACTION_UNAVAILABLE: {
    status: 409,
    message: 'This decision is not available for this item. Refresh the page.',
  },
  // SRS 3.2.21.1 second factor of administrators
  ADMIN_2FA_REQUIRED: {
    status: 403,
    message: 'Enter the code from your authenticator app.',
  },
  ADMIN_2FA_INVALID: {
    status: 400,
    message: 'The code is incorrect. Try again.',
  },
  ADMIN_2FA_LOCKED: {
    status: 429,
    message: 'Too many wrong codes. Try again in 15 minutes.',
  },
  ADMIN_2FA_NOT_SET_UP: {
    status: 409,
    message: 'Set up two-factor authentication first.',
  },
  // SRS 3.2.22 user management
  ADMIN_SELF_ACTION: {
    status: 409,
    message: 'You cannot do this with your own account.',
  },
  ADMIN_LAST_ADMIN: {
    status: 409,
    message: 'The platform must keep at least one administrator.',
  },
  ADMIN_TARGET_IS_ADMIN: {
    status: 409,
    message:
      'Revoke the administrator role before blocking or deleting this account.',
  },
  USER_NOT_ACTIVE: {
    status: 409,
    message: 'This action is not available for this account.',
  },
  // SRS 3.2.23 category management
  CATEGORY_NOT_FOUND: { status: 404, message: 'Category not found.' },
  CATEGORY_NAME_TAKEN: {
    status: 409,
    message: 'A category with this name already exists.',
  },
  CATEGORY_IN_USE: {
    status: 409,
    message:
      'This category is used by announcements or gatherings and cannot be deleted.',
  },
} as const;

export type ErrorCode = keyof typeof ERR;

/** Error with a stable machine readable `code` (used by the web client for translation). */
export class AppException extends HttpException {
  constructor(
    public readonly code: ErrorCode,
    extra: Partial<
      Omit<ErrorResponseDto, 'statusCode' | 'code' | 'message'>
    > = {},
    message?: string,
  ) {
    super(
      {
        statusCode: ERR[code].status,
        code,
        message: message ?? ERR[code].message,
        ...extra,
      },
      ERR[code].status,
    );
  }
}

export function validationFailed(
  fields: Record<string, FieldErrorResponseDto>,
): AppException {
  return new AppException('VALIDATION_FAILED', { fields });
}

/** Active items blocking immediate erasure (SRS 3.2.22.5 / 3.6). */
export class AccountDeletionHoldsDto {
  activeAssignments: number;
  openComplaints: number;
}

/** Current self-service account deletion state (SRS 3.2.22.5). */
export class AccountDeletionStatusResponseDto {
  deletionRequestedAt: string | null;
  holds: AccountDeletionHoldsDto;
  blockedByLastAdmin: boolean;
}

/** Result of submitting a self-service account deletion request (SRS 3.2.22.5). */
export class DeleteAccountResponseDto {
  status: 'deleted' | 'on_hold';
  code: 'ACCOUNT_DELETED' | 'ACCOUNT_DELETION_ON_HOLD';
  message: string;
  deletionRequestedAt: string | null;
  holds: AccountDeletionHoldsDto;
}

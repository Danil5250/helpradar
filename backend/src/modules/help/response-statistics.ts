/** First volunteer send for the request aliased as "a". Invitations are excluded. */
export const FIRST_RESPONSE_SQL =
  '(SELECT min("r"."sent_at") FROM "volunteer_response_events" "r" WHERE "r"."announcement_id" = "a"."id")';

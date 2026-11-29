/** What the browser needs to connect to Stream; the token expires after an hour. */
export class ChatSessionResponseDto {
  apiKey: string;
  baseUrl: string | null;
  userId: string;
  token: string;
}

export class OpenChatResponseDto {
  channelId: string;
}

/** The announcement or the gathering shown above the messages. */
export class ChatContextResponseDto {
  type: 'announcement' | 'gathering';
  id: number;
  title: string;
  available: boolean;
  isOwner: boolean;
  /** Only for the author and the confirmed volunteer. */
  exactLocation: { latitude: number; longitude: number } | null;
}

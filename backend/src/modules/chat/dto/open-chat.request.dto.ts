import { ApiProperty } from '@nestjs/swagger';
import { IsInt, Max, Min } from 'class-validator';

const MAX_ID = 999_999_999;

export class OpenChatRequestDto {
  @ApiProperty({ description: 'The announcement the dialogue is about' })
  @IsInt()
  @Min(1)
  @Max(MAX_ID)
  announcementId: number;

  @ApiProperty({ description: 'The other participant of the help response' })
  @IsInt()
  @Min(1)
  @Max(MAX_ID)
  userId: number;
}

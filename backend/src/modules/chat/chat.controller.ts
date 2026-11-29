import {
  Body,
  Controller,
  Get,
  HttpCode,
  Param,
  Post,
  UseGuards,
} from '@nestjs/common';
import { ApiCookieAuth, ApiOperation, ApiTags } from '@nestjs/swagger';
import type { AuthUser } from '../auth/auth-user';
import { CurrentUser } from '../auth/current-user.decorator';
import { SessionAuthGuard } from '../auth/guards/session-auth.guard';
import { ChatService } from './chat.service';
import {
  ChatContextResponseDto,
  ChatSessionResponseDto,
  OpenChatResponseDto,
} from './dto/chat.response.dto';
import { OpenChatRequestDto } from './dto/open-chat.request.dto';

@ApiTags('Chat')
@ApiCookieAuth()
@UseGuards(SessionAuthGuard)
@Controller('chat')
export class ChatController {
  constructor(private readonly chat: ChatService) {}

  @Post('session')
  @HttpCode(200)
  @ApiOperation({ summary: 'Token for connecting to the chat (SRS 3.2.16)' })
  session(@CurrentUser() user: AuthUser): Promise<ChatSessionResponseDto> {
    return this.chat.session(user);
  }

  @Post('channels')
  @HttpCode(200)
  @ApiOperation({ summary: 'Open the dialogue of a help response' })
  open(
    @CurrentUser() user: AuthUser,
    @Body() dto: OpenChatRequestDto,
  ): Promise<OpenChatResponseDto> {
    return this.chat.open(user, dto);
  }

  @Get('channels/:id')
  @ApiOperation({ summary: 'What the dialogue is about' })
  context(
    @CurrentUser() user: AuthUser,
    @Param('id') id: string,
  ): Promise<ChatContextResponseDto> {
    return this.chat.context(user, id);
  }
}

import { Injectable, PipeTransform } from '@nestjs/common';
import { AppException } from '../../common/errors';

/** A malformed id can never match a gathering: answer like "not found". */
@Injectable()
export class ParseGatheringIdPipe implements PipeTransform<string, number> {
  transform(value: string): number {
    if (!/^\d{1,9}$/.test(value))
      throw new AppException('GATHERING_UNAVAILABLE');
    return Number(value);
  }
}

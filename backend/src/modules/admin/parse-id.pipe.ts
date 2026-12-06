import { Injectable, PipeTransform } from '@nestjs/common';
import { AppException } from '../../common/errors';

/** Positive integer route parameter; anything else is simply "not found". */
@Injectable()
export class ParseIdPipe implements PipeTransform<string, number> {
  transform(value: string): number {
    const id = Number(value);
    if (!/^\d{1,10}$/.test(value) || !Number.isSafeInteger(id) || id < 1)
      throw new AppException('NOT_FOUND');
    return id;
  }
}

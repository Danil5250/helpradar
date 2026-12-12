import {
  Column,
  Entity,
  Index,
  JoinColumn,
  ManyToOne,
  PrimaryGeneratedColumn,
} from 'typeorm';
import { Announcement } from '../../announcement/entities/announcement.entity';
import { Volunteer } from '../../users/entities/volunteer.entity';

/** One row per volunteer send, even when the same HelpResponse is reused. */
@Entity('volunteer_response_events')
@Index('idx_response_events_request', ['announcementId', 'sentAt'])
@Index('idx_response_events_volunteer', ['volunteerId', 'sentAt'])
export class VolunteerResponseEvent {
  @PrimaryGeneratedColumn()
  id: number;

  @Column({ type: 'int' })
  announcementId: number;

  @ManyToOne(() => Announcement, { onDelete: 'CASCADE', nullable: false })
  @JoinColumn({ name: 'announcement_id' })
  announcement: Announcement;

  @Column({ type: 'int' })
  volunteerId: number;

  @ManyToOne(() => Volunteer, { onDelete: 'CASCADE', nullable: false })
  @JoinColumn({ name: 'volunteer_id' })
  volunteer: Volunteer;

  @Column({ type: 'timestamptz' })
  sentAt: Date;
}

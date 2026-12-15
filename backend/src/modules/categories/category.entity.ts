import {
  Column,
  Entity,
  OneToMany,
  PrimaryGeneratedColumn,
  Unique,
} from 'typeorm';
import { Announcement } from '../announcement/entities/announcement.entity';

/** SRS 3.4.11 Category class (data store D8). The initial values come from Appendix A.2. */
@Entity('categories')
@Unique('UQ_categories_name_uk', ['nameUk'])
export class Category {
  @PrimaryGeneratedColumn()
  id: number;

  /** English name. It keeps the `name` key, so clients that only know one name still read it. */
  @Column({ type: 'varchar', length: 50, unique: true })
  name: string;

  /** Ukrainian name; the administrator edits both (SRS 3.2.23). */
  @Column({ name: 'name_uk', type: 'varchar', length: 50 })
  nameUk: string;

  @OneToMany(() => Announcement, (announcement) => announcement.category)
  announcements?: Announcement[];
}

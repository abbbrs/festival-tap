import { ComponentFixture, TestBed } from '@angular/core/testing';

import { TapList } from './tap-list';

describe('TapList', () => {
  let component: TapList;
  let fixture: ComponentFixture<TapList>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [TapList],
    }).compileComponents();

    fixture = TestBed.createComponent(TapList);
    component = fixture.componentInstance;
    await fixture.whenStable();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});

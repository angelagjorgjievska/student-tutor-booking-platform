alter table lesson_materials
    add column if not exists stored_file_name varchar(255);

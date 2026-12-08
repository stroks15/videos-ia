-- Private object storage for rendered videos and their supporting assets.
insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values (
  'lizh4ck-renders',
  'lizh4ck-renders',
  false,
  524288000,
  array['video/mp4','image/png','audio/mpeg','audio/wav','text/vtt','application/json']
)
on conflict (id) do update
set public = false,
    file_size_limit = excluded.file_size_limit,
    allowed_mime_types = excluded.allowed_mime_types;
